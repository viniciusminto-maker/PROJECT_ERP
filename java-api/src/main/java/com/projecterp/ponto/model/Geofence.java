package com.projecterp.ponto.model;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Virtual fence (geofence) math: haversine distance in meters and the evaluation of a position against the active
 * fences of an employee. A position is INSIDE when it is in ANY active fence (distance - GPS accuracy <= radius); the
 * distance, place and radius reported are the ones of the fence closest to its border (the one that contains it, if
 * any).
 */
public final class Geofence {
    private Geofence() {}

    /** Earth radius used by the haversine (meters) */
    public static final double EARTH_RADIUS_M = 6_371_000;

    /** an active fence: center, radius in meters and its name */
    public record Fence(double lat, double lng, long radius, String name) {}

    /** the result: rounded distance to the center of the chosen fence, outside flag, its name and radius */
    public record Evaluation(long distance, boolean outside, String location, long radius) {}

    /** a position read from a signature ("lat, lng (±x m)") */
    public record Position(double lat, double lng, Long accuracy) {}

    private static final Pattern GEO =
            Pattern.compile("(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)(?:\\s*\\(±\\s*(\\d+))?");

    /** haversine distance in meters (StrictMath: the same results on every machine) */
    public static double distance(double lat1, double lng1, double lat2, double lng2) {
        double dLat = rad(lat2 - lat1);
        double dLng = rad(lng2 - lng1);
        double h = StrictMath.pow(StrictMath.sin(dLat / 2), 2)
                + StrictMath.cos(rad(lat1)) * StrictMath.cos(rad(lat2)) * StrictMath.pow(StrictMath.sin(dLng / 2), 2);
        return 2 * EARTH_RADIUS_M * StrictMath.asin(Math.min(1, Math.sqrt(h)));
    }

    private static double rad(double degrees) {
        return degrees * Math.PI / 180;
    }

    /** null when there is no active fence or no position */
    public static Evaluation evaluate(Double lat, Double lng, Long accuracy, List<Fence> fences) {
        if (fences == null || fences.isEmpty() || lat == null || lng == null) return null;
        double p = accuracy == null ? 0 : accuracy;
        Fence best = null;
        long bestDistance = 0;
        double bestOff = Double.POSITIVE_INFINITY;
        for (Fence c : fences) {
            long d = Math.round(distance(c.lat(), c.lng(), lat, lng));
            double off = d - p - c.radius(); // <= 0: inside this fence
            if (best == null || off < bestOff) {
                best = c;
                bestDistance = d;
                bestOff = off;
            }
        }
        return new Evaluation(bestDistance, bestOff > 0, best.name() == null ? "" : best.name(), best.radius());
    }

    /** "lat, lng (±x m)" -> position; null when the text has none */
    public static Position readPosition(String text) {
        if (text == null) return null;
        Matcher m = GEO.matcher(text);
        if (!m.find()) return null;
        return new Position(
                Double.parseDouble(m.group(1)),
                Double.parseDouble(m.group(2)),
                m.group(3) == null || m.group(3).isEmpty() ? null : Long.valueOf(m.group(3)));
    }
}
