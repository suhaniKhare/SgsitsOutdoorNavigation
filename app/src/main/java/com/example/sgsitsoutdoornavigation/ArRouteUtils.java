package com.example.sgsitsoutdoornavigation;

import android.location.Location;

import com.google.android.gms.maps.model.LatLng;

import java.util.ArrayList;
import java.util.List;

public class ArRouteUtils {

  public static List<LatLng> getSpacedGuidePoints(List<LatLng> route, float minDistanceMeters) {
    List<LatLng> result = new ArrayList<>();

    if (route == null || route.isEmpty()) return result;

    result.add(route.get(0));
    LatLng lastAdded = route.get(0);

    for (int i = 1; i < route.size(); i++) {
      LatLng current = route.get(i);

      float[] distance = new float[1];
      Location.distanceBetween(
              lastAdded.latitude, lastAdded.longitude,
              current.latitude, current.longitude,
              distance
      );

      if (distance[0] >= minDistanceMeters) {
        result.add(current);
        lastAdded = current;
      }
    }

    LatLng lastRoutePoint = route.get(route.size() - 1);
    LatLng lastGuidePoint = result.get(result.size() - 1);

    if (!lastGuidePoint.equals(lastRoutePoint)) {
      result.add(lastRoutePoint);
    }

    return result;
  }

  public static int findNearestPointIndex(LatLng userLocation, List<LatLng> points) {
    if (userLocation == null || points == null || points.isEmpty()) return -1;

    int nearestIndex = 0;
    float minDistance = Float.MAX_VALUE;

    for (int i = 0; i < points.size(); i++) {
      float[] distance = new float[1];
      Location.distanceBetween(
              userLocation.latitude, userLocation.longitude,
              points.get(i).latitude, points.get(i).longitude,
              distance
      );

      if (distance[0] < minDistance) {
        minDistance = distance[0];
        nearestIndex = i;
      }
    }

    return nearestIndex;
  }

  public static float calculateBearing(LatLng from, LatLng to) {
    Location start = new Location("start");
    start.setLatitude(from.latitude);
    start.setLongitude(from.longitude);

    Location end = new Location("end");
    end.setLatitude(to.latitude);
    end.setLongitude(to.longitude);

    return start.bearingTo(end);
  }

  public static boolean isCloseToDestination(LatLng current, LatLng destination, float thresholdMeters) {
    if (current == null || destination == null) return false;

    float[] distance = new float[1];
    Location.distanceBetween(
            current.latitude, current.longitude,
            destination.latitude, destination.longitude,
            distance
    );

    return distance[0] <= thresholdMeters;
  }
}