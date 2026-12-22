package dev.atok.server.shared.geo;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Small geodesy helpers. Coordinates follow RFC 7946: [longitude, latitude] in WGS84. */
public final class GeoUtils {

    public static final double EARTH_RADIUS_M = 6_371_008.8;
    public static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private GeoUtils() {
    }

    public static double distanceM(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    public static Point point(double lon, double lat) {
        return FACTORY.createPoint(new Coordinate(lon, lat));
    }

    public static Map<String, Object> pointJson(double lon, double lat) {
        return Map.of("type", "Point", "coordinates", List.of(lon, lat));
    }

    /** Converts a GeoJSON Polygon or MultiPolygon map to JTS. */
    @SuppressWarnings("unchecked")
    public static Geometry toJts(Map<String, Object> geometry) {
        String type = (String) geometry.get("type");
        Object coords = geometry.get("coordinates");
        return switch (type) {
            case "Polygon" -> polygon((List<List<List<Number>>>) coords);
            case "MultiPolygon" -> {
                List<List<List<List<Number>>>> polys = (List<List<List<List<Number>>>>) coords;
                yield FACTORY.createMultiPolygon(polys.stream().map(GeoUtils::polygon)
                        .toArray(org.locationtech.jts.geom.Polygon[]::new));
            }
            case "Point" -> {
                List<Number> c = (List<Number>) coords;
                yield point(c.get(0).doubleValue(), c.get(1).doubleValue());
            }
            default -> throw new IllegalArgumentException("Unsupported geometry type " + type);
        };
    }

    private static org.locationtech.jts.geom.Polygon polygon(List<List<List<Number>>> rings) {
        LinearRing shell = ring(rings.getFirst());
        LinearRing[] holes = rings.stream().skip(1).map(GeoUtils::ring).toArray(LinearRing[]::new);
        return FACTORY.createPolygon(shell, holes);
    }

    private static LinearRing ring(List<List<Number>> pts) {
        List<Coordinate> list = new ArrayList<>();
        for (List<Number> p : pts) {
            list.add(new Coordinate(p.get(0).doubleValue(), p.get(1).doubleValue()));
        }
        if (!list.getFirst().equals2D(list.getLast())) {
            list.add(list.getFirst());
        }
        return FACTORY.createLinearRing(list.toArray(Coordinate[]::new));
    }

    /** Approximates a circle as a 64-point polygon (used for circular geofences and drawings). */
    public static Map<String, Object> circlePolygon(double lon, double lat, double radiusM) {
        List<List<Double>> ring = new ArrayList<>();
        for (int i = 0; i <= 64; i++) {
            double bearing = 2 * Math.PI * (i % 64) / 64;
            ring.add(destination(lon, lat, radiusM, bearing));
        }
        return Map.of("type", "Polygon", "coordinates", List.of(ring));
    }

    static List<Double> destination(double lon, double lat, double distanceM, double bearingRad) {
        double d = distanceM / EARTH_RADIUS_M;
        double lat1 = Math.toRadians(lat);
        double lon1 = Math.toRadians(lon);
        double lat2 = Math.asin(Math.sin(lat1) * Math.cos(d) + Math.cos(lat1) * Math.sin(d) * Math.cos(bearingRad));
        double lon2 = lon1 + Math.atan2(Math.sin(bearingRad) * Math.sin(d) * Math.cos(lat1),
                Math.cos(d) - Math.sin(lat1) * Math.sin(lat2));
        return List.of(Math.toDegrees(lon2), Math.toDegrees(lat2));
    }
}
