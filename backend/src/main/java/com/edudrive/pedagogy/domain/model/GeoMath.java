package com.edudrive.pedagogy.domain.model;

import java.util.List;

/** Calculs géographiques purs (distance parcourue). */
public final class GeoMath {
    private static final double EARTH_RADIUS_KM = 6371.0088;
    private GeoMath() { }

    /** Formule de Haversine : distance entre deux points sur une sphère. */
    public static double haversineKm(TrackPoint a, TrackPoint b) {
        double dLat = Math.toRadians(b.latitude() - a.latitude());
        double dLon = Math.toRadians(b.longitude() - a.longitude());
        double h = Math.pow(Math.sin(dLat / 2), 2)
            + Math.cos(Math.toRadians(a.latitude())) * Math.cos(Math.toRadians(b.latitude()))
              * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h));
    }

    public static double totalKm(List<TrackPoint> points) {
        double sum = 0;
        for (int i = 1; i < points.size(); i++) {
            sum += haversineKm(points.get(i - 1), points.get(i));
        }
        return sum;
    }
}