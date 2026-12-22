package dev.atok.server.tracking;

import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
public class TrackingController {

    private final TrackingService tracking;
    private final GeofenceService geofences;

    public TrackingController(TrackingService tracking, GeofenceService geofences) {
        this.tracking = tracking;
        this.geofences = geofences;
    }

    /** Batch upload from the mobile app (also used to flush positions buffered while offline). */
    @PostMapping("/api/tracking/locations")
    public Map<String, Object> ingest(CurrentUser user, @RequestBody TrackingService.LocationBatch batch) {
        return tracking.ingest(user, batch);
    }

    @GetMapping("/api/tracking/positions")
    public List<Map<String, Object>> positions(CurrentUser user,
                                               @RequestParam(required = false) Double minLon,
                                               @RequestParam(required = false) Double minLat,
                                               @RequestParam(required = false) Double maxLon,
                                               @RequestParam(required = false) Double maxLat,
                                               @RequestParam(defaultValue = "false") boolean onlineOnly) {
        if (minLon != null && (minLat == null || maxLon == null || maxLat == null)) {
            throw ApiException.badRequest("BBOX_INCOMPLETE", "Send minLon, minLat, maxLon and maxLat together");
        }
        return tracking.positions(user, minLon, minLat, maxLon, maxLat, onlineOnly);
    }

    @GetMapping("/api/tracking/nearest")
    public List<Map<String, Object>> nearest(CurrentUser user, @RequestParam double lat, @RequestParam double lon,
                                             @RequestParam(defaultValue = "5") int limit,
                                             @RequestParam(required = false) String teamId,
                                             @RequestParam(defaultValue = "true") boolean onlineOnly,
                                             @RequestParam(defaultValue = "false") boolean publish) {
        return tracking.nearest(user, lat, lon, limit, teamId, onlineOnly, publish);
    }

    @GetMapping("/api/tracking/history/{personnelId}")
    public List<PositionRecord> history(CurrentUser user, @PathVariable String personnelId,
                                        @RequestParam(required = false) Instant from,
                                        @RequestParam(required = false) Instant to) {
        return tracking.history(user, personnelId, from, to);
    }

    @GetMapping("/api/tracking/stats")
    public Map<String, Object> stats() {
        return tracking.stats();
    }

    public record SosRequest(double lat, double lon, String note) {
    }

    @PostMapping("/api/tracking/sos")
    public void sos(CurrentUser user, @RequestBody SosRequest request) {
        tracking.sos(user, request.lat(), request.lon(), request.note());
    }

    @GetMapping("/api/geofences")
    public List<Map<String, Object>> geofences() {
        return geofences.list();
    }

    @PostMapping("/api/geofences")
    public Map<String, Object> create(CurrentUser user, @RequestBody GeofenceService.GeofenceRequest request) {
        requireOperator(user);
        return geofences.create(request, user.id());
    }

    @DeleteMapping("/api/geofences/{id}")
    public void delete(CurrentUser user, @PathVariable String id) {
        requireOperator(user);
        geofences.deactivate(id);
    }

    @GetMapping("/api/geofences/alerts")
    public List<GeofenceAlert> alerts(@RequestParam(defaultValue = "100") int limit) {
        return geofences.recentAlerts(Math.min(limit, 500));
    }

    static void requireOperator(CurrentUser user) {
        if (!user.isOperator()) {
            throw ApiException.forbidden("OPERATOR_ONLY", "Only AYM operators can do this");
        }
    }
}
