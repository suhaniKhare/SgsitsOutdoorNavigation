package com.example.sgsitsoutdoornavigation;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.maps.model.LatLng;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * This class handles the 'Brain' of the navigation.
 * It communicates with Google Directions API to fetch the walking path.
 */
public class NavigationController {

    private static final String MAPS_API_KEY_METADATA = "com.google.android.geo.API_KEY";

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final String apiKey;

    public NavigationController(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiKey = loadApiKey();
    }

    /**
     * Interface to send the resulting path back to the MainActivity
     */
    public interface PathCallback {
        void onPathFound(List<LatLng> polyline);
        void onFailure(String error);
    }

    /**
     * Fetches the walking route between two points using Google Directions API.
     *
     * @param origin   Starting GPS coordinates (Current Location)
     * @param dest     Target GPS coordinates (from CampusData)
     * @param callback Result handler
     */
    public void getWalkingPath(LatLng origin, LatLng dest, PathCallback callback) {
        if (callback == null) {
            return;
        }

        if (origin == null || dest == null) {
            postFailure(callback, "Origin or destination is missing.");
            return;
        }

        if (apiKey == null || apiKey.isEmpty()) {
            postFailure(callback, "Google Maps API key is missing.");
            return;
        }

        new Thread(() -> {
            HttpURLConnection conn = null;

            try {
                String originParam = origin.latitude + "," + origin.longitude;
                String destinationParam = dest.latitude + "," + dest.longitude;
                String urlString = "https://maps.googleapis.com/maps/api/directions/json"
                        + "?origin=" + URLEncoder.encode(originParam, StandardCharsets.UTF_8.name())
                        + "&destination=" + URLEncoder.encode(destinationParam, StandardCharsets.UTF_8.name())
                        + "&mode=walking"
                        + "&key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name());

                URL url = new URL(urlString);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);

                if (conn.getResponseCode() != 200) {
                    postFailure(callback, "Failed to fetch path. HTTP Code: " + conn.getResponseCode());
                    return;
                }

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder resultBuilder = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    resultBuilder.append(line);
                }
                reader.close();

                JSONObject jsonResponse = new JSONObject(resultBuilder.toString());
                String status = jsonResponse.optString("status", "");
                if (!"OK".equals(status)) {
                    postFailure(callback, "Directions API error: " + status);
                    return;
                }

                JSONArray routes = jsonResponse.optJSONArray("routes");
                if (routes == null || routes.length() == 0) {
                    postFailure(callback, "No routes found for this path.");
                    return;
                }

                JSONObject route = routes.getJSONObject(0);
                JSONObject overviewPolyline = route.optJSONObject("overview_polyline");
                if (overviewPolyline == null) {
                    postFailure(callback, "Route geometry is missing.");
                    return;
                }

                String encodedPath = overviewPolyline.optString("points", "");
                if (encodedPath.isEmpty()) {
                    postFailure(callback, "Route geometry is empty.");
                    return;
                }

                List<LatLng> path = decodePolyline(encodedPath);
                if (path == null || path.size() < 2) {
                    postFailure(callback, "Decoded route is invalid.");
                    return;
                }

                postSuccess(callback, path);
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

    private String loadApiKey() {
        try {
            ApplicationInfo appInfo = appContext.getPackageManager().getApplicationInfo(
                    appContext.getPackageName(),
                    PackageManager.GET_META_DATA
            );

            if (appInfo.metaData != null) {
                return appInfo.metaData.getString(MAPS_API_KEY_METADATA);
            }
        } catch (Exception ignored) {
            return null;
        }

        return null;
    }

    //decodePolyline() converts the encoded route string returned by Google Directions API into a normal
    // list of GPS points (LatLng) so the map can draw the route and AR can place anchors along it.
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
