package com.example.sgsitsoutdoornavigation;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.ar.core.Anchor;
import com.google.ar.core.Config;
import com.google.ar.core.Earth;
import com.google.ar.core.Frame;
import com.google.ar.core.TrackingState;
import com.google.ar.sceneform.ux.ArFragment;

import java.util.ArrayList;
import java.util.List;

public class CameraActivity extends AppCompatActivity implements OnMapReadyCallback {

    private Spinner destinationSpinner;
    private GoogleMap mMap;
    private static final int REQUEST_CODE = 101;
    private static final float GUIDE_POINT_SPACING_METERS = 2.0f;
    private static final float MIN_ARROW_DISTANCE_METERS = 1.5f;
    private static final float MAX_ARROW_DISTANCE_METERS = 25.0f;
    private static final int MAX_ARROWS_TO_RENDER = 12;

    private ArFragment arFragment;
    private PathArrowRenderer arrowRenderer;
    private List<LatLng> currentRoutePoints;
    private boolean arrowModelLoaded = false;
    private boolean arrowPlaced = false;
    private boolean destinationSelectionInitialized = false;
    private String pendingDestinationName = null;
    private TextView diagnosticText;

    // Location Tracking
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private LatLng currentLocation = null;

    // Logic Modules
    private NavigationController navigationController;
    private MapRenderer mapRenderer;

    //onCreate() is the starting function of CameraActivity;
    // it runs when this screen opens. In your file, it loads the layout,
    // finds the UI views like the spinner and AR fragment, creates the location client,
    // checks camera permission, and if permission is available it starts the three main setups:
    // AR, map, and location updates.



    //onCreate() starts the screen, sets up the views, and checks if required permissions are already given.
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera);

        destinationSpinner = findViewById(R.id.destinationSpinner);
        diagnosticText = findViewById(R.id.diagnosticText);
        arFragment = (ArFragment) getSupportFragmentManager().findFragmentById(R.id.arFragment);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        boolean hasCameraPermission =
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                        == PackageManager.PERMISSION_GRANTED;

        boolean hasLocationPermission =
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;

        if (hasCameraPermission && hasLocationPermission) {
            setupAR();
            initMap();
            startLocationUpdates();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.CAMERA,
                            Manifest.permission.ACCESS_FINE_LOCATION
                    },
                    REQUEST_CODE
            );
        }
    }

    //onRequestPermissionsResult() runs after the user answers the permission popup and
    // starts the AR flow only if the needed permissions are granted.

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_CODE) {
            boolean cameraGranted = false;
            boolean locationGranted = false;

            for (int i = 0; i < permissions.length; i++) {
                if (Manifest.permission.CAMERA.equals(permissions[i])) {
                    cameraGranted = grantResults[i] == PackageManager.PERMISSION_GRANTED;
                } else if (Manifest.permission.ACCESS_FINE_LOCATION.equals(permissions[i])) {
                    locationGranted = grantResults[i] == PackageManager.PERMISSION_GRANTED;
                }
            }

            if (cameraGranted && locationGranted) {
                setupAR();
                initMap();
                startLocationUpdates();
            } else {
                Toast.makeText(this, "Camera and location permissions are required", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }



    // --- AR NAVIGATION LOGIC ---

    //setupAR() prepares the AR navigation part of the app.
    // It loads the arrow model, turns on Geospatial mode, and
    // whenever AR tracking is ready, it places route arrows as anchors in real-world positions
    // and rotates them to point along the path.

    //Yes, it is necessary. Without setupAR(), the app will not prepare the AR system,
    // will not enable geospatial anchors, and will not place any route arrows in the real world.
    private void setupAR() {
        if (arFragment == null) {
            return;
        }

        arrowRenderer = new PathArrowRenderer(this, arFragment.getArSceneView().getScene());
        arrowRenderer.loadModel(() -> arrowModelLoaded = true,
                () -> Toast.makeText(this, "Failed to load 3D Arrow", Toast.LENGTH_SHORT).show());

        arFragment.setOnSessionConfigurationListener((session, config) ->
                config.setGeospatialMode(Config.GeospatialMode.ENABLED));

        arFragment.getArSceneView().getScene().addOnUpdateListener(frameTime -> {
            if (arrowPlaced) {
                return;
            }

            if (!arrowModelLoaded) {
                showDiagnosticMessage("Arrow model is still loading");
                return;
            }

            if (currentRoutePoints == null) {
                showDiagnosticMessage("Route not loaded yet");
                return;
            }

            if (currentLocation == null) {
                showDiagnosticMessage("Waiting for GPS location");
                return;
            }

            Frame frame = arFragment.getArSceneView().getArFrame();
            if (frame == null || arFragment.getArSceneView().getSession() == null) {
                showDiagnosticMessage("AR session is not ready yet");
                return;
            }

            Earth earth = arFragment.getArSceneView().getSession().getEarth();
            if (earth == null || earth.getTrackingState() != TrackingState.TRACKING) {
                showDiagnosticMessage("Geospatial tracking is not ready");
                return;
            }

            try {
                renderRouteAnchors(earth);
            } catch (Exception e) {
                showDiagnosticMessage("Anchor rendering failed: " + e.getMessage());
                e.printStackTrace();
            }
        });
    }



    //renderRouteAnchors() takes the route points and actually places the AR arrows on them.
    // It picks the nearby guide points, creates geospatial anchors at those positions, and
    // rotates each arrow so it points toward the next point on the path.

    //Yes, that is completely okay. You can keep the current altitude approximation for now
    // and update it later if you notice arrows floating too high
    // or sinking into the ground during real testing.

    private void renderRouteAnchors(Earth earth) {
        arrowRenderer.clearArrows();

        List<LatLng> spacedPoints = ArRouteUtils.getSpacedGuidePoints(currentRoutePoints, GUIDE_POINT_SPACING_METERS);
        if (spacedPoints.size() < 2) {
            showDiagnosticMessage("Route has too few guide points");
            arrowPlaced = true;
            return;
        }

        int renderStartIndex = findRenderStartIndex(currentLocation, spacedPoints);
        if (renderStartIndex < 0 || renderStartIndex >= spacedPoints.size()) {
            showDiagnosticMessage("Could not find a forward route point");
            arrowPlaced = true;
            return;
        }

        List<Integer> visiblePointIndexes = new ArrayList<>();
        float routeDistanceFromStart = 0f;

        for (int i = renderStartIndex; i < spacedPoints.size(); i++) {
            if (i > renderStartIndex) {
                routeDistanceFromStart += distanceBetween(spacedPoints.get(i - 1), spacedPoints.get(i));
            }

            if (routeDistanceFromStart > MAX_ARROW_DISTANCE_METERS) {
                break;
            }

            LatLng point = spacedPoints.get(i);
            float distanceFromUser = distanceBetween(currentLocation, point);
            if (distanceFromUser >= MIN_ARROW_DISTANCE_METERS) {
                visiblePointIndexes.add(i);
            }
        }

        if (visiblePointIndexes.isEmpty()) {
            showDiagnosticMessage("No visible arrows in front of you");
            arrowPlaced = true;
            return;
        }

        int arrowCount = Math.min(visiblePointIndexes.size(), MAX_ARROWS_TO_RENDER);
        double anchorAltitude = earth.getCameraGeospatialPose().getAltitude() - 1.5;
        float[] quaternion = new float[]{0f, 0f, 0f, 1f};

        for (int i = 0; i < arrowCount; i++) {
            int pointIndex = visiblePointIndexes.get(i);
            LatLng point = spacedPoints.get(pointIndex);

            Anchor anchor = earth.createAnchor(
                    point.latitude,
                    point.longitude,
                    anchorAltitude,
                    quaternion
            );

            float arrowBearing = getAnchorBearing(currentLocation, spacedPoints, pointIndex);
            float rotationAngle = -arrowBearing;

            arrowRenderer.addArrow(anchor, rotationAngle);
        }

        clearDiagnosticMessage();
        arrowPlaced = true;
    }

    private void showDiagnosticMessage(String message) {
        if (diagnosticText == null) {
            return;
        }

        diagnosticText.setText(message);
        diagnosticText.setVisibility(View.VISIBLE);
    }

    private void clearDiagnosticMessage() {
        if (diagnosticText == null) {
            return;
        }

        diagnosticText.setText("");
        diagnosticText.setVisibility(View.GONE);
    }

    //findRenderStartIndex() finds the route point from where arrow rendering should begin.
    // It checks where the user is currently positioned on the route and
    // chooses the next suitable point ahead of the user, so arrows start forward on the path instead of behind.
    private int findRenderStartIndex(LatLng userLocation, List<LatLng> points) {
        if (userLocation == null || points == null || points.size() < 2) {
            return -1;
        }

        int bestSegmentStartIndex = -1;
        double bestProjectionFraction = 0d;
        double minDistanceSquared = Double.MAX_VALUE;

        for (int i = 0; i < points.size() - 1; i++) {
            ProjectionResult projection = projectPointOntoSegment(
                    userLocation,
                    points.get(i),
                    points.get(i + 1)
            );

            if (projection.distanceSquared < minDistanceSquared) {
                minDistanceSquared = projection.distanceSquared;
                bestSegmentStartIndex = i;
                bestProjectionFraction = projection.fraction;
            }
        }

        if (bestSegmentStartIndex < 0) {
            return -1;
        }

        int candidateIndex = bestProjectionFraction >= 0.5d
                ? bestSegmentStartIndex + 1
                : bestSegmentStartIndex;

        while (candidateIndex < points.size()
                && distanceBetween(userLocation, points.get(candidateIndex)) < MIN_ARROW_DISTANCE_METERS) {
            candidateIndex++;
        }

        return candidateIndex < points.size() ? candidateIndex : points.size() - 1;
    }

    //Yes, it is still required. ArRouteUtils.calculateBearing() only calculates the direction between two points,
    // but getAnchorBearing() decides which two points should be used for a specific arrow.
    // So calculateBearing() does the angle math, while getAnchorBearing() chooses the correct points for that arrow.

    private float getAnchorBearing(LatLng userLocation, List<LatLng> points, int pointIndex) {
        if (pointIndex >= 0 && pointIndex + 1 < points.size()) {
            return ArRouteUtils.calculateBearing(points.get(pointIndex), points.get(pointIndex + 1));
        }

        if (userLocation != null && pointIndex >= 0 && pointIndex < points.size()) {
            return ArRouteUtils.calculateBearing(userLocation, points.get(pointIndex));
        }

        return 0f;
    }
    //distanceBetween() calculates the distance in meters between two GPS points.
    // We use it whenever we need to know how far the user is from a route point or
    // how far one route point is from another.
    private float distanceBetween(LatLng from, LatLng to) {
        float[] distance = new float[1];
        Location.distanceBetween(
                from.latitude, from.longitude,
                to.latitude, to.longitude,
                distance
        );
        return distance[0];
    }

    //projectPointOntoSegment() finds the closest position of the user on one route segment,
    // where a segment means the line between two consecutive route points.
    // We use it to understand where the user lies on the route path, so we can start arrows from the route
    // ahead instead of just using the nearest point.

    private ProjectionResult projectPointOntoSegment(LatLng point, LatLng segmentStart, LatLng segmentEnd) {
        double startLat = segmentStart.latitude;
        double startLng = segmentStart.longitude;
        double endLat = segmentEnd.latitude;
        double endLng = segmentEnd.longitude;
        double pointLat = point.latitude;
        double pointLng = point.longitude;

        double segmentLat = endLat - startLat;
        double segmentLng = endLng - startLng;
        double segmentLengthSquared = (segmentLat * segmentLat) + (segmentLng * segmentLng);

        if (segmentLengthSquared == 0d) {
            double distanceLat = pointLat - startLat;
            double distanceLng = pointLng - startLng;
            return new ProjectionResult(0d, (distanceLat * distanceLat) + (distanceLng * distanceLng));
        }

        double pointVectorLat = pointLat - startLat;
        double pointVectorLng = pointLng - startLng;
        double fraction = ((pointVectorLat * segmentLat) + (pointVectorLng * segmentLng)) / segmentLengthSquared;
        fraction = Math.max(0d, Math.min(1d, fraction));

        double projectedLat = startLat + (fraction * segmentLat);
        double projectedLng = startLng + (fraction * segmentLng);
        double distanceLat = pointLat - projectedLat;
        double distanceLng = pointLng - projectedLng;
        double distanceSquared = (distanceLat * distanceLat) + (distanceLng * distanceLng);

        return new ProjectionResult(fraction, distanceSquared);
    }

    //
    //ProjectionResult is a small helper class that stores the result returned by projectPointOntoSegment().
    // It keeps two values: how far along the route segment the projected point lies (fraction), and
    // how close the user is to that segment (distanceSquared).
    private static class ProjectionResult {
        private final double fraction;
        private final double distanceSquared;

        private ProjectionResult(double fraction, double distanceSquared) {
            this.fraction = fraction;
            this.distanceSquared = distanceSquared;
        }
    }

    // --- MAP & LOCATION BOILERPLATE (Kept from your code) ---

    //startLocationUpdates() starts listening for the user’s live GPS location.
    // Whenever the location changes, it updates currentLocation and marks arrowPlaced = false
    // so the AR arrows can be recalculated and redrawn from the new position.
    private void startLocationUpdates() {
        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000)
                .setMinUpdateIntervalMillis(1500).build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                for (Location location : locationResult.getLocations()) {
                    currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                    // When location changes, allow AR to redraw once for better accuracy
                    arrowPlaced = false;

                    if (pendingDestinationName != null) {
                        String destinationToStart = pendingDestinationName;
                        pendingDestinationName = null;
                        startNavigationLogic(destinationToStart);
                    }
                }
            }
        };

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
            if (mMap != null) mMap.setMyLocationEnabled(true);
        }
    }

    private void startNavigationLogic(String destinationName) {
        LatLng destCoords = CampusData.getCoords(destinationName);
        if (currentLocation == null) {
            Toast.makeText(this, "Waiting for GPS...", Toast.LENGTH_SHORT).show();
            pendingDestinationName = destinationName;
            return;
        }

        pendingDestinationName = null;

        if (destCoords != null && navigationController != null && mMap != null) {
            if (mapRenderer != null) {
                mapRenderer.showDestinationMarker(destCoords, destinationName);
            }
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(destCoords, 18f));
            navigationController.getWalkingPath(currentLocation, destCoords, new NavigationController.PathCallback() {
                @Override
                public void onPathFound(List<LatLng> polyline) {
                    runOnUiThread(() -> {
                        mapRenderer.drawPath(polyline);
                        currentRoutePoints = polyline;
                        arrowPlaced = false;
                    });
                }
                @Override
                public void onFailure(String error) {
                    runOnUiThread(() ->
                            Toast.makeText(CameraActivity.this, error, Toast.LENGTH_SHORT).show());
                }
            });
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }

        if (arrowRenderer != null) {
            arrowRenderer.clearArrows();
        }
    }

    private void initMap() {
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.mapFragment);
        if (mapFragment != null) mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mapRenderer = new MapRenderer(mMap);
        navigationController = new NavigationController(this);
        setupDestinationDropdown();
        if (currentLocation != null) mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 17f));
    }

    private void setupDestinationDropdown() {
        List<String> destinations = CampusData.getAllNames();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, destinations);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        destinationSpinner.setAdapter(adapter);
        destinationSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (!destinationSelectionInitialized) {
                    destinationSelectionInitialized = true;
                    return;
                }

                startNavigationLogic(destinations.get(pos));
            }
            @Override
            public void onNothingSelected(AdapterView<?> p) {}
        });
    }
}
