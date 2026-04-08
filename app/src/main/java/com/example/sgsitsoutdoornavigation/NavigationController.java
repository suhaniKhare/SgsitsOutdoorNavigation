package com.example.sgsitsoutdoornavigation;

import android.os.Handler;
import android.os.Looper;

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

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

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

    //getWalkingPath() requests the walking route between the user’s current location and
    // the selected destination. It usually sends those two points to your routing service,
    // gets back the path as a list of route coordinates, and then returns that path through the callback so
    // the map can draw it and the AR system can place arrows on it.
    public void getWalkingPath(LatLng origin, LatLng dest, PathCallback callback) {
        if (callback == null) {
            return;
        }

        if (origin == null || dest == null) {
            postFailure(callback, "Origin or destination is missing.");
            return;
        }

        // Network calls must run on a background thread in Android
        new Thread(() -> {
            HttpURLConnection conn = null;

            try {
                // OSRM requires format: longitude,latitude
                String urlString = "https://router.project-osrm.org/route/v1/foot/" +
                        origin.longitude + "," + origin.latitude + ";" +
                        dest.longitude + "," + dest.latitude + "?overview=full&geometries=polyline";

                URL url = new URL(urlString);
                conn = (HttpURLConnection) url.openConnection();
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
                        String encodedPath = route.optString("geometry", "");

                        if (encodedPath.isEmpty()) {
                            postFailure(callback, "Route geometry is empty.");
                            return;
                        }

                        // Decode it into a list of Lat/Lng coordinates
                        List<LatLng> path = decodePolyline(encodedPath);
                        if (path == null || path.size() < 2) {
                            postFailure(callback, "Decoded route is invalid.");
                            return;
                        }

                        postSuccess(callback, path);
                    } else {
                        postFailure(callback, "No routes found for this path.");
                    }
                } else {
                    postFailure(callback, "Failed to fetch path. HTTP Code: " + conn.getResponseCode());
                }
            } catch (Exception e) {
                postFailure(callback, "API Error: " + e.getMessage());
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }).start();
    }

    private void postSuccess(PathCallback callback, List<LatLng> path) {
        mainHandler.post(() -> callback.onPathFound(path));
    }

    private void postFailure(PathCallback callback, String error) {
        mainHandler.post(() -> callback.onFailure(error));
    }

    //decodePolyline() converts the encoded route string returned by OSRM into a normal
    // list of GPS points (LatLng). In simple words, OSRM gives the path in compressed form,
    // and this method expands it into actual coordinates so the map can draw the route and
    // AR can place anchors along it.
    private List<LatLng> decodePolyline(String encoded) {
        List<LatLng> poly = new ArrayList<>();
        int index = 0;
        int len = encoded.length();
        int lat = 0;
        int lng = 0;

        while (index < len) {
            int b;
            int shift = 0;
            int result = 0;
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
