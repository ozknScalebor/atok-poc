package dev.atok.aydes.sim.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Simulated AYDES routing service. Returns a straight-line route with an estimated duration. */
@RestController
@RequestMapping("/routing/v1")
public class RoutingController {

    private static final double EARTH_RADIUS_M = 6_371_008.8;
    private static final double SPEED_MPS = 40_000d / 3600d;

    @GetMapping("/route")
    public Map<String, Object> route(@RequestParam double fromLon, @RequestParam double fromLat,
                                     @RequestParam double toLon, @RequestParam double toLat) {
        List<List<Double>> coords = new ArrayList<>();
        for (int i = 0; i <= 10; i++) {
            double f = i / 10d;
            coords.add(List.of(fromLon + (toLon - fromLon) * f, fromLat + (toLat - fromLat) * f));
        }
        double distance = haversine(fromLat, fromLon, toLat, toLon);
        return Map.of("type", "Feature",
                "geometry", Map.of("type", "LineString", "coordinates", coords),
                "properties", Map.of("distanceM", Math.round(distance), "durationS", Math.round(distance / SPEED_MPS),
                        "simulated", true));
    }

    static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(a));
    }
}
