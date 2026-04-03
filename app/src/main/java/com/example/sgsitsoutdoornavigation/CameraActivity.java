package com.example.sgsitsoutdoornavigation;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.List;
import java.util.concurrent.ExecutionException;

public class CameraActivity extends AppCompatActivity implements OnMapReadyCallback {

    private Spinner destinationSpinner;
    private PreviewView previewView;
    private GoogleMap mMap;
    private static final int REQUEST_CODE = 101;

    // Logic Modules
    private NavigationController navigationController;
    private MapRenderer mapRenderer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera);

        previewView = findViewById(R.id.previewView);
        destinationSpinner = findViewById(R.id.destinationSpinner);

        // Check permissions and start components
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
            initMap();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION},
                    REQUEST_CODE
            );
        }
    }

    private void setupDestinationDropdown() {
        List<String> destinations = CampusData.getAllNames();

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                destinations
        );

        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        destinationSpinner.setAdapter(adapter);

        destinationSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = destinations.get(position);
                startNavigationLogic(selected);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void startNavigationLogic(String destinationName) {
        LatLng destCoords = CampusData.getCoords(destinationName);

        // Static starting point for testing (SGSITS Main Gate)
        LatLng startPoint = new LatLng(22.7258, 75.8720);

        if (destCoords != null && navigationController != null) {
            // Zoom map to the destination
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(destCoords, 18f));

            // Request the path from Suhani's NavigationController
            navigationController.getWalkingPath(startPoint, destCoords, new NavigationController.PathCallback() {
                @Override
                public void onPathFound(List<LatLng> polyline) {
                    runOnUiThread(() -> {
                        // Use the MapRenderer to draw the blue line
                        mapRenderer.drawPath(polyline);
                        Toast.makeText(CameraActivity.this, "Path found to " + destinationName, Toast.LENGTH_SHORT).show();
                    });
                }

                @Override
                public void onFailure(String error) {
                    runOnUiThread(() ->
                            Toast.makeText(CameraActivity.this, "Error: " + error, Toast.LENGTH_SHORT).show()
                    );
                }
            });
        }
    }


    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview);

            } catch (ExecutionException | InterruptedException e) {
                e.printStackTrace();
                Toast.makeText(this, "Camera initialization failed", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void initMap() {
        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.mapFragment);

        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        // Initialize the Brain and Artist
        mapRenderer = new MapRenderer(mMap);

        // OSRM does not require an API Key
        navigationController = new NavigationController();

        // Now that map is ready, setup the dropdown
        setupDestinationDropdown();

        // Initial camera position (SGSITS Indore)
        LatLng sgsits = new LatLng(22.7258, 75.8720);
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(sgsits, 17f));

        // Map UI Settings
        mMap.getUiSettings().setCompassEnabled(true);
        mMap.getUiSettings().setMapToolbarEnabled(false);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
                initMap();
            } else {
                Toast.makeText(this, "Permissions are required to run navigation.", Toast.LENGTH_SHORT).show();
            }
        }
    }
}