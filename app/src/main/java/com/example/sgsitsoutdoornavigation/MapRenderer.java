package com.example.sgsitsoutdoornavigation;

import android.graphics.Color;

import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.util.List;

/**
 * This class is the 'Artist'.
 * Its only job is to draw and style the navigation path on the Map.
 */

public class MapRenderer {

    private final GoogleMap mMap;
    private Polyline currentPolyline;
    private Marker destinationMarker;

    public MapRenderer(GoogleMap googleMap) {
        this.mMap = googleMap;
    }

    /**
     * Draws a styled blue line connecting all points in the path.
     */

    public void drawPath(List<LatLng> pathPoints) {
        if (pathPoints == null || pathPoints.isEmpty()) {
            clearPath();
            return;
        }

        // 1. Clean up: Remove the previous line if it exists
        if (currentPolyline != null) {
            currentPolyline.remove();
        }

        // 2. Style the line: SGSITS Blue, 12 pixels wide, Rounded joints
        PolylineOptions options = new PolylineOptions()
                .addAll(pathPoints)
                .color(Color.BLUE) // You can change this to any Hex color
                .width(12f)
                .geodesic(true)
                .clickable(false);

        // 3. Paint it on the Map
        currentPolyline = mMap.addPolyline(options);
    }

    public void showDestinationMarker(LatLng destination, String title) {
        if (destination == null) {
            return;
        }

        if (destinationMarker != null) {
            destinationMarker.remove();
        }

        destinationMarker = mMap.addMarker(
                new MarkerOptions()
                        .position(destination)
                        .title(title != null ? title : "Destination")
        );
    }

    /**
     * Clears the navigation line from the map (e.g., when navigation ends)
     */
    public void clearPath() {
        if (currentPolyline != null) {
            currentPolyline.remove();
            currentPolyline = null;
        }
    }

    public void clearDestinationMarker() {
        if (destinationMarker != null) {
            destinationMarker.remove();
            destinationMarker = null;
        }
    }

}
