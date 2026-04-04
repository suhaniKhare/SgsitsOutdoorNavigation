package com.example.sgsitsoutdoornavigation;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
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
import com.google.android.gms.maps.model.LatLng;

import com.google.ar.core.Anchor;
import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.sceneform.ux.ArFragment;

import java.util.List;

public class ArNavigationActivity extends AppCompatActivity {

    private static final int REQUEST_CODE = 201;

    private Spinner destinationSpinner;
    private ArFragment arFragment;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;

    private NavigationController navigationController;
    private PathArrowRenderer pathArrowRenderer;

    private LatLng currentLocation;
    private LatLng selectedDestination;
    private List<LatLng> fullRoute;
    private List<LatLng> guidePoints;

    private boolean isModelLoaded = false;
    private String currentDestinationName = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ar_navigation);

        destinationSpinner = findViewById(R.id.destinationSpinnerAr);
        arFragment = (ArFragment) getSupportFragmentManager().findFragmentById(R.id.arFragmentNavigation);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        navigationController = new NavigationController();

        setupDestinationSpinner();
        initArrowRenderer();

        if (hasRequiredPermissions()) {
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

    private boolean hasRequiredPermissions() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void setupDestinationSpinner() {
        List<String> destinations = CampusData.getAllNames();

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                destinations
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        destinationSpinner.setAdapter(adapter);

        destinationSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                currentDestinationName = destinations.get(position);
                selectedDestination = CampusData.getCoords(currentDestinationName);

                if (currentLocation != null && selectedDestination != null) {
                    fetchRouteAndStartNavigation();
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
    }

    private void initArrowRenderer() {
        if (arFragment == null) {
            Toast.makeText(this, "AR Fragment not found", Toast.LENGTH_LONG).show();
            return;
        }

        pathArrowRenderer = new PathArrowRenderer(this, arFragment.getArSceneView().getScene());
        pathArrowRenderer.loadModel(
                () -> runOnUiThread(() -> {
                    isModelLoaded = true;
                    Toast.makeText(this, "3D arrow loaded", Toast.LENGTH_SHORT).show();
                }),
                () -> runOnUiThread(() ->
                        Toast.makeText(this, "Failed to load arrow.glb", Toast.LENGTH_LONG).show()
                )
        );
    }

    private void fetchRouteAndStartNavigation() {
        if (currentLocation == null || selectedDestination == null) return;

        navigationController.getWalkingPath(currentLocation, selectedDestination, new NavigationController.PathCallback() {
            @Override
            public void onPathFound(List<LatLng> polyline) {
                runOnUiThread(() -> {
                    fullRoute = polyline;
                    guidePoints = ArRouteUtils.getSpacedGuidePoints(polyline, 8f);

                    Toast.makeText(
                            ArNavigationActivity.this,
                            "Route ready for " + currentDestinationName,
                            Toast.LENGTH_SHORT
                    ).show();

                    updateArrowDirection();
                });
            }

            @Override
            public void onFailure(String error) {
                runOnUiThread(() ->
                        Toast.makeText(ArNavigationActivity.this, error, Toast.LENGTH_LONG).show()
                );
            }
        });
    }

    private void startLocationUpdates() {
        LocationRequest locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                3000
        ).setMinUpdateIntervalMillis(1500).build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                for (Location location : locationResult.getLocations()) {
                    currentLocation = new LatLng(location.getLatitude(), location.getLongitude());

                    if (selectedDestination != null && fullRoute == null) {
                        fetchRouteAndStartNavigation();
                    }

                    updateArrowDirection();

                    if (selectedDestination != null &&
                            ArRouteUtils.isCloseToDestination(currentLocation, selectedDestination, 8f)) {
                        Toast.makeText(ArNavigationActivity.this, "Destination reached", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        };

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    Looper.getMainLooper()
            );
        }
    }

    private void updateArrowDirection() {
        if (!isModelLoaded) return;
        if (arFragment == null) return;
        if (pathArrowRenderer == null) return;
        if (currentLocation == null) return;
        if (guidePoints == null || guidePoints.size() < 2) return;
        if (arFragment.getArSceneView().getSession() == null) return;

        int nearestIndex = ArRouteUtils.findNearestPointIndex(currentLocation, guidePoints);
        if (nearestIndex < 0) return;

        int nextIndex = Math.min(nearestIndex + 1, guidePoints.size() - 1);
        if (nearestIndex == nextIndex) return;

        LatLng nextPoint = guidePoints.get(nextIndex);
        float bearing = ArRouteUtils.calculateBearing(currentLocation, nextPoint);

        Frame frame = arFragment.getArSceneView().getArFrame();
        if (frame == null) return;

        float centerX = arFragment.getArSceneView().getWidth() / 2f;
        float centerY = arFragment.getArSceneView().getHeight() / 2f;

        for (HitResult hit : frame.hitTest(centerX, centerY)) {
            if (hit.getTrackable() instanceof Plane &&
                    ((Plane) hit.getTrackable()).isPoseInPolygon(hit.getHitPose())) {

                Anchor anchor = hit.createAnchor();
                pathArrowRenderer.placeArrow(anchor, bearing);
                break;
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }

        if (pathArrowRenderer != null) {
            pathArrowRenderer.clearArrow();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_CODE) {
            if (hasRequiredPermissions()) {
                startLocationUpdates();
            } else {
                Toast.makeText(this, "Camera and location permissions are required", Toast.LENGTH_LONG).show();
            }
        }
    }
}