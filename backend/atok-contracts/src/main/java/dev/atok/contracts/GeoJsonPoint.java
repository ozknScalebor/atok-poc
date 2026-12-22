package dev.atok.contracts;

import java.util.List;

/** RFC 7946 point. Coordinates are [longitude, latitude] in OGC:CRS84. */
public record GeoJsonPoint(String type, List<Double> coordinates) {

    public static GeoJsonPoint of(double lon, double lat) {
        return new GeoJsonPoint("Point", List.of(lon, lat));
    }

    public double lon() {
        return coordinates.get(0);
    }

    public double lat() {
        return coordinates.get(1);
    }
}
