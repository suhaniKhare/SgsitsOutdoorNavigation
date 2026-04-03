package com.example.sgsitsoutdoornavigation;

import com.google.maps.DirectionsApi;
import com.google.maps.GeoApiContext;
import com.google.maps.model.DirectionsResult;
import com.google.android.gms.maps.model.LatLng;
import com.google.maps.model.TravelMode;


import java.util.ArrayList;
import java.util.List;

/**
 * This class handles the 'Brain' of the navigation.
 * It communicates with Google Directions API to fetch the walking path.
 */

public class NavigationController {

    private final GeoApiContext geoApiContext;

    // Constructor requires the API Key to authenticate w   ith Google Cloud
    public NavigationController(String apiKey) {
        geoApiContext = new GeoApiContext.Builder()
                .apiKey(apiKey)
                .build();
    }

    /**
     * Interface to send the resulting path back to the MainActivity
     */

    public interface PathCallback {
        void onPathFound(List<LatLng> polyline);
        void onFailure(String error);
    }

    /**
     * Fetches the walking route between two points.
     * @param origin Starting GPS coordinates (Current Location)
     * @param dest Target GPS coordinates (from CampusData)
     * @param callback Result handler
     */

    public void getWalkingPath(LatLng origin, LatLng dest, PathCallback callback) {

        // Network calls must run on a background thread in Android
        new Thread(() -> {
            try {
                DirectionsResult result = DirectionsApi.newRequest(geoApiContext)
                        .mode(TravelMode.WALKING) // Specifically set for pedestrians
                        .origin(new com.google.maps.model.LatLng(origin.latitude, origin.longitude))
                        .destination(new com.google.maps.model.LatLng(dest.latitude, dest.longitude))
                        .await();

                if (result.routes != null && result.routes.length > 0) {
                    // Extract the encoded 'Blue Line' string from Google
                    String encodedPath = result.routes[0].overviewPolyline.getEncodedPath();

                    // Decode it into a list of Lat/Lng coordinates
                    List<LatLng> path = decodePolyline(encodedPath);
                    callback.onPathFound(path);
                } else {
                    callback.onFailure("No routes found for this path.");
                }
            } catch (Exception e) {
                callback.onFailure("API Error: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Helper method: Decodes the compressed Google Polyline string
     * into a List of human-readable LatLng points.
     */

    private List<LatLng> decodePolyline(String encoded) {
        List<LatLng> poly = new ArrayList<>();
        int index = 0, len = encoded.length();
        int lat = 0, lng = 0;

        while (index < len) {
            int b, shift = 0, result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20);
            int dlat = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lat += dlat;

            shift = 0;
            result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20);
            int dlng = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lng += dlng;

            poly.add(new LatLng((double) lat / 1E5, (double) lng / 1E5));
        }
        return poly;
    }

}
