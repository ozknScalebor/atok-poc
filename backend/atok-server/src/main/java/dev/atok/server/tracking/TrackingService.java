package dev.atok.server.tracking;

import dev.atok.server.identity.SettingsService;
import dev.atok.server.interop.ReferenceDataService;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.events.DomainEvents.AnalysisPublished;
import dev.atok.server.shared.geo.GeoUtils;
import dev.atok.server.shared.realtime.RealtimeHub;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
public class TrackingService {

    public static final int MAX_BATCH = 500;

    private final LocationStore store;
    private final GeofenceService geofences;
    private final LocationVisibilityPolicy visibility;
    private final SettingsService settings;
    private final ReferenceDataService reference;
    private final RealtimeHub hub;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final Map<String, PositionRecord> pendingBroadcast = new ConcurrentHashMap<>();

    public TrackingService(LocationStore store, GeofenceService geofences, LocationVisibilityPolicy visibility,
                           SettingsService settings, ReferenceDataService reference, RealtimeHub hub,
                           ApplicationEventPublisher events, Clock clock) {
        this.store = store;
        this.geofences = geofences;
        this.visibility = visibility;
        this.settings = settings;
        this.reference = reference;
        this.hub = hub;
        this.events = events;
        this.clock = clock;
    }

    public record LocationPoint(double lat, double lon, Double accuracyM, Double altitudeM, Double speedMps,
                                Double headingDeg, Integer batteryPct, Instant recordedAt, String source) {
    }

    public record LocationBatch(List<LocationPoint> points) {
    }

    public Map<String, Object> ingest(CurrentUser user, LocationBatch batch) {
        if (batch == null || batch.points() == null || batch.points().isEmpty()) {
            throw ApiException.badRequest("POINTS_REQUIRED", "Send at least one point");
        }
        if (batch.points().size() > MAX_BATCH) {
            throw ApiException.badRequest("BATCH_TOO_LARGE", "At most " + MAX_BATCH + " points per request");
        }
        Instant now = clock.instant();
        int accepted = 0;
        List<LocationPoint> points = new ArrayList<>(batch.points());
        points.sort(Comparator.comparing(p -> p.recordedAt() == null ? now : p.recordedAt()));
        for (LocationPoint p : points) {
            if (Math.abs(p.lat()) > 90 || Math.abs(p.lon()) > 180) {
                continue;
            }
            Instant at = p.recordedAt() == null ? now : p.recordedAt();
            if (at.isAfter(now.plusSeconds(300))) {
                continue;
            }
            PositionRecord r = new PositionRecord(user.id(), user.name(), user.callSign(), user.institutionId(),
                    user.teamId(), p.lat(), p.lon(), p.accuracyM(), p.speedMps(), p.headingDeg(), p.batteryPct(),
                    p.source() == null ? "GNSS" : p.source(), at, now);
            store.put(r);
            geofences.evaluate(r);
            accepted++;
        }
        store.latest(user.id()).ifPresent(r -> pendingBroadcast.put(r.personnelId(), r));
        return Map.of("accepted", accepted, "intervalSeconds", settings.get().getLocationIntervalSeconds());
    }

    /** Sends changed positions to AYM screens once a second instead of once per update. */
    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.SECONDS)
    void broadcast() {
        if (pendingBroadcast.isEmpty()) {
            return;
        }
        List<PositionRecord> batch = new ArrayList<>(pendingBroadcast.values());
        batch.forEach(r -> pendingBroadcast.remove(r.personnelId(), r));
        Instant now = clock.instant();
        hub.toOps("positions", batch.stream().map(r -> view(r, now)).toList());
    }

    public List<Map<String, Object>> positions(CurrentUser viewer, Double minLon, Double minLat, Double maxLon,
                                               Double maxLat, boolean onlineOnly) {
        Instant now = clock.instant();
        return store.allLatest().stream()
                .filter(r -> minLon == null || (r.lon() >= minLon && r.lon() <= maxLon && r.lat() >= minLat && r.lat() <= maxLat))
                .filter(r -> !onlineOnly || isOnline(r, now))
                .filter(r -> visibility.canSee(viewer, r))
                .map(r -> view(r, now))
                .toList();
    }

    public List<Map<String, Object>> nearest(CurrentUser viewer, double lat, double lon, int limit, String teamId,
                                             boolean onlineOnly, boolean publish) {
        Instant now = clock.instant();
        int n = Math.clamp(limit, 1, 50);
        List<Map<String, Object>> result = store.allLatest().stream()
                .filter(r -> teamId == null || teamId.equals(r.teamId()))
                .filter(r -> !onlineOnly || isOnline(r, now))
                .filter(r -> visibility.canSee(viewer, r))
                .map(r -> Map.entry(r, GeoUtils.distanceM(lat, lon, r.lat(), r.lon())))
                .sorted(Map.Entry.comparingByValue())
                .limit(n)
                .map(e -> {
                    Map<String, Object> v = new LinkedHashMap<>(view(e.getKey(), now));
                    v.put("distanceM", Math.round(e.getValue() * 10) / 10.0);
                    return (Map<String, Object>) v;
                })
                .toList();
        if (publish) {
            Map<String, Object> input = new LinkedHashMap<>();
            input.put("point", GeoUtils.pointJson(lon, lat));
            input.put("limit", n);
            input.put("teamId", teamId);
            Map<String, Object> payload = Map.of("analysisType", "NEAREST_PERSONNEL", "input", input,
                    "results", result.stream().map(r -> Map.of("personnelId", r.get("id"), "distanceM", r.get("distanceM"))).toList(),
                    "generatedAt", now.toString());
            events.publishEvent(new AnalysisPublished(Ids.newId("ana"), payload, reference.defaultIncidentId()));
        }
        return result;
    }

    public List<PositionRecord> history(CurrentUser viewer, String personnelId, Instant from, Instant to) {
        PositionRecord latest = store.latest(personnelId).orElseThrow(() -> ApiException.notFound("Position"));
        if (!visibility.canSee(viewer, latest)) {
            throw ApiException.forbidden("NOT_VISIBLE", "Position of this person is not visible to you");
        }
        return store.history(personnelId, from, to);
    }

    public List<PositionRecord> allLatest() {
        return List.copyOf(store.allLatest());
    }

    public List<PositionRecord> historyOf(String personnelId, Instant from, Instant to) {
        return store.history(personnelId, from, to);
    }

    public boolean isOnline(PositionRecord r, Instant now) {
        return Duration.between(r.receivedAt(), now).getSeconds() <= settings.get().onlineThresholdSeconds();
    }

    public Map<String, Object> stats() {
        Instant now = clock.instant();
        long online = store.allLatest().stream().filter(r -> isOnline(r, now)).count();
        return Map.of("known", store.size(), "online", online, "streams", hub.connections());
    }

    public void sos(CurrentUser user, double lat, double lon, String note) {
        hub.toOps("alert", Map.of("kind", "SOS", "id", Ids.newId("sos"), "personnelId", user.id(),
                "personnelName", String.valueOf(user.name()), "lat", lat, "lon", lon,
                "note", note == null ? "" : note, "occurredAt", clock.instant().toString()));
    }

    public Map<String, Object> view(PositionRecord r, Instant now) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", r.personnelId());
        v.put("name", r.displayName());
        v.put("callSign", r.callSign());
        v.put("institutionId", r.institutionId());
        v.put("institutionName", reference.institutionName(r.institutionId()));
        v.put("teamId", r.teamId());
        v.put("teamName", reference.teamName(r.teamId()));
        v.put("lat", r.lat());
        v.put("lon", r.lon());
        v.put("accuracyM", r.accuracyM());
        v.put("speedMps", r.speedMps());
        v.put("headingDeg", r.headingDeg());
        v.put("batteryPct", r.batteryPct());
        v.put("recordedAt", r.recordedAt().toString());
        v.put("online", isOnline(r, now));
        return v;
    }
}
