package com.example.sgsitsoutdoornavigation;

import android.location.Location;

import com.google.android.gms.maps.model.LatLng;

import java.util.ArrayList;
import java.util.List;

public class ArRouteUtils {

  // get SpacedGuidePoints is required becuase :
  //getSpacedGuidePoints() is used to turn the route polyline into evenly spaced AR placement points,
  // because raw route points from the navigation path are often irregularly spaced.
  // This helps place anchors and arrows at a consistent distance,
  // so the AR path looks smooth and doesn’t have arrows clustered in some areas and missing in others.

  //Yes, you still need it even with the Google Anchor API,
  // because the Anchor API only tells you how to place an anchor at a given geographic point;
  // it does not generate good intermediate points along the route for you.
  // getSpacedGuidePoints() is what creates those evenly spaced route positions so your anchors and arrows appear smoothly along the path.

  public static List<LatLng> getSpacedGuidePoints(List<LatLng> route, float minDistanceMeters) {
    List<LatLng> result = new ArrayList<>();

    if (route == null || route.isEmpty() || minDistanceMeters <= 0f) return result;

    result.add(route.get(0));

    LatLng segmentStart = route.get(0);
    float distanceSinceLastGuidePoint = 0f;

    for (int i = 1; i < route.size(); i++) {
      LatLng segmentEnd = route.get(i);

      float[] segmentDistance = new float[1];
      Location.distanceBetween(
              segmentStart.latitude, segmentStart.longitude,
              segmentEnd.latitude, segmentEnd.longitude,
              segmentDistance
      );

      float remainingSegmentDistance = segmentDistance[0];
      if (remainingSegmentDistance <= 0f) {
        segmentStart = segmentEnd;
        continue;
      }

      while (distanceSinceLastGuidePoint + remainingSegmentDistance >= minDistanceMeters) {
        float distanceNeeded = minDistanceMeters - distanceSinceLastGuidePoint;
        float fraction = distanceNeeded / remainingSegmentDistance;

        LatLng interpolatedPoint = interpolate(segmentStart, segmentEnd, fraction);
        result.add(interpolatedPoint);

        segmentStart = interpolatedPoint;
        remainingSegmentDistance -= distanceNeeded;
        distanceSinceLastGuidePoint = 0f;
      }

      distanceSinceLastGuidePoint += remainingSegmentDistance;
      segmentStart = segmentEnd;
    }

    LatLng lastRoutePoint = route.get(route.size() - 1);
    LatLng lastGuidePoint = result.get(result.size() - 1);

    if (!sameCoordinate(lastGuidePoint, lastRoutePoint)) {
      result.add(lastRoutePoint);
    }

    return result;
  }

  //interpolate() calculates a new point between two route points by taking a fraction of the distance from the start point to the end point.
  // We use it to create missing intermediate guide points, so if two route points are far apart, we can still place anchors every few meters between them.

  private static LatLng interpolate(LatLng start, LatLng end, float fraction) {
    double latitude = start.latitude + ((end.latitude - start.latitude) * fraction);
    double longitude = start.longitude + ((end.longitude - start.longitude) * fraction);
    return new LatLng(latitude, longitude);
  }

  //sameCoordinate() checks whether two LatLng points have exactly the same latitude and longitude values.
  // We use it to avoid adding a duplicate final guide point and to prevent bearing calculation between identical points, which would be unnecessary.

  private static boolean sameCoordinate(LatLng first, LatLng second) {
    return Double.compare(first.latitude, second.latitude) == 0
            && Double.compare(first.longitude, second.longitude) == 0;
  }

  //The Anchor API is placing the arrow at the correct real-world location,
  // while calculateBearing() tells the arrow which way to face after it is placed.
  // So in simple terms: Anchor API answers “where should the arrow appear?”,
  // and calculateBearing() answers “which direction should that arrow point?”.



  public static float calculateBearing(LatLng from, LatLng to) {
    if (from == null || to == null) {
      return 0f;
    }

    if (sameCoordinate(from, to)) {
      return 0f;
    }

    Location start = new Location("start");
    start.setLatitude(from.latitude);
    start.setLongitude(from.longitude);

    Location end = new Location("end");
    end.setLatitude(to.latitude);
    end.setLongitude(to.longitude);

    return start.bearingTo(end);
  }
}
