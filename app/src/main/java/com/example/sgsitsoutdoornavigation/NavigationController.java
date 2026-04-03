package com.example.sgsitsoutdoornavigation;

import com.google.android.gms.maps.model.LatLng;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * This class handles the 'Brain' of the navigation.
 * It communicates with the free OSRM public API to fetch the walking path.
 */

public class NavigationController {

    // Constructor requires no API key anymore since OSRM is free!
    public NavigationController() {
    }

    /**
     * Interface to send the resulting path back to the MainActivity
     */
    public interface PathCallback {
        void onPathFound(List<LatLng> polyline);
        void onFailure(String error);
    }

    /**
     * Fetches the walking route between two points using OSRM.
     * 
     * @param origin   Starting GPS coordinates (Current Location)
     * @param dest     Target GPS coordinates (from CampusData)
     * @param callback Result handler
     */
    public void getWalkingPath(LatLng origin, LatLng dest, PathCallback callback) {

        // Network calls must run on a background thread in Android
        new Thread(() -> {
            try {
                // OSRM requires format: longitude,latitude
                String urlString = "https://router.project-osrm.org/route/v1/foot/" +
                        origin.longitude + "," + origin.latitude + ";" +
                        dest.longitude + "," + dest.latitude + "?overview=full&geometries=polyline";

                URL url = new URL(urlString);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);

                if (conn.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder resultBuilder = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        resultBuilder.append(line);
                    }
                    reader.close();

                    JSONObject jsonResponse = new JSONObject(resultBuilder.toString());
                    JSONArray routes = jsonResponse.optJSONArray("routes");

                    if (routes != null && routes.length() > 0) {
                        JSONObject route = routes.getJSONObject(0);
                        // Extract the encoded 'Blue Line' string from OSRM
                        String encodedPath = route.getString("geometry");

                        // Decode it into a list of Lat/Lng coordinates
                        List<LatLng> path = decodePolyline(encodedPath);
                        callback.onPathFound(path);
                    } else {
                        callback.onFailure("No routes found for this path.");
                    }
                } else {
                    callback.onFailure("Failed to fetch path. HTTP Code: " + conn.getResponseCode());
                }

                conn.disconnect();
            } catch (Exception e) {
                callback.onFailure("API Error: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Helper method: Decodes the compressed Polyline string
     * OSRM geometry uses exactly the same encoding as Google's Polyline format!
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
