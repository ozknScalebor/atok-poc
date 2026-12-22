package dev.atok.server.tracking;

import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.events.DomainEvents.GeofenceAlertRaised;
import dev.atok.server.shared.geo.GeoUtils;
import dev.atok.server.shared.realtime.RealtimeHub;
import dev.atok.server.tracking.GeofenceRepositories.GeofenceAlertRepository;
import dev.atok.server.tracking.GeofenceRepositories.GeofenceRepository;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Enter/exit detection against active geofences, with prepared JTS geometries for speed. */
@Service
public class GeofenceService {

    private final GeofenceRepository fences;
    private final GeofenceAlertRepository alerts;
    private final RealtimeHub hub;
    private final ApplicationEventPublisher events;
    private final ObjectMapper mapper;
    private final Clock clock;

    private volatile List<Prepared> active;
    /** Which fences each person is currently inside. */
    private final Map<String, Set<String>> inside = new ConcurrentHashMap<>();

    record Prepared(Geofence fence, PreparedGeometry geometry) {
    }

    public record GeofenceRequest(String name, String incidentId, Map<String, Object> geometry, Double centerLon,
                                  Double centerLat, Double radiusM, Boolean alertOnEnter, Boolean alertOnExit) {
    }

    public GeofenceService(GeofenceRepository fences, GeofenceAlertRepository alerts, RealtimeHub hub,
                           ApplicationEventPublisher events, ObjectMapper mapper, Clock clock) {
        this.fences = fences;
        this.alerts = alerts;
        this.hub = hub;
        this.events = events;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public Map<String, Object> create(GeofenceRequest req, String userId) {
        Map<String, Object> geometry = req.geometry();
        if (geometry == null && req.centerLon() != null && req.centerLat() != null && req.radiusM() != null) {
            geometry = GeoUtils.circlePolygon(req.centerLon(), req.centerLat(), req.radiusM());
        }
        if (geometry == null) {
            throw ApiException.badRequest("GEOMETRY_REQUIRED", "Send a polygon or a centre and radius");
        }
        try {
            if (!GeoUtils.toJts(geometry).isValid()) {
                throw ApiException.badRequest("GEOMETRY_INVALID", "Polygon is not valid");
            }
        } catch (IllegalArgumentException | ClassCastException e) {
            throw ApiException.badRequest("GEOMETRY_INVALID", e.getMessage());
        }
        Geofence g = fences.save(new Geofence(Ids.newId("gf"), req.name(), req.incidentId(), mapper.writeValueAsString(geometry),
                req.alertOnEnter() == null || req.alertOnEnter(), req.alertOnExit() == null || req.alertOnExit(),
                userId, clock.instant()));
        active = null;
        Map<String, Object> view = view(g);
        hub.toOps("geofence", view);
        return view;
    }

    @Transactional
    public void deactivate(String id) {
        Geofence g = fences.findById(id).orElseThrow(() -> ApiException.notFound("Geofence"));
        g.setActive(false);
        active = null;
        hub.toOps("geofence", Map.of("id", id, "active", false));
    }

    public List<Map<String, Object>> list() {
        return fences.findByActiveTrue().stream().map(this::view).toList();
    }

    public List<GeofenceAlert> recentAlerts(int limit) {
        return alerts.findAllByOrderByOccurredAtDesc(PageRequest.of(0, limit));
    }

    /** Checks one new position; raises ENTER / EXIT alerts on transitions. */
    public void evaluate(PositionRecord p) {
        List<Prepared> list = prepared();
        if (list.isEmpty()) {
            return;
        }
        Set<String> current = inside.computeIfAbsent(p.personnelId(), k -> ConcurrentHashMap.newKeySet());
        var point = GeoUtils.point(p.lon(), p.lat());
        for (Prepared f : list) {
            boolean in = f.geometry().contains(point);
            boolean was = current.contains(f.fence().getId());
            if (in && !was) {
                current.add(f.fence().getId());
                if (f.fence().isAlertOnEnter()) {
                    raise(f.fence(), p, "ENTER");
                }
            } else if (!in && was) {
                current.remove(f.fence().getId());
                if (f.fence().isAlertOnExit()) {
                    raise(f.fence(), p, "EXIT");
                }
            }
        }
    }

    private void raise(Geofence fence, PositionRecord p, String transition) {
        GeofenceAlert a = alerts.save(new GeofenceAlert(Ids.newId("gfa"), fence, p, transition));
        hub.toOps("alert", Map.of("kind", "GEOFENCE", "id", a.getId(), "geofenceName", fence.getName(),
                "personnelId", p.personnelId(), "personnelName", String.valueOf(p.displayName()), "transition", transition,
                "lat", p.lat(), "lon", p.lon(), "occurredAt", p.recordedAt().toString()));
        events.publishEvent(new GeofenceAlertRaised(a.getId()));
    }

    private List<Prepared> prepared() {
        List<Prepared> list = active;
        if (list == null) {
            list = fences.findByActiveTrue().stream()
                    .map(f -> new Prepared(f, PreparedGeometryFactory.prepare(GeoUtils.toJts(parse(f.getGeometryJson())))))
                    .toList();
            active = list;
        }
        return list;
    }

    Map<String, Object> parse(String json) {
        return mapper.readValue(json, new TypeReference<Map<String, Object>>() {
        });
    }

    public Map<String, Object> view(Geofence g) {
        return Map.of("id", g.getId(), "name", g.getName(), "incidentId", g.getIncidentId() == null ? "" : g.getIncidentId(),
                "geometry", parse(g.getGeometryJson()), "alertOnEnter", g.isAlertOnEnter(), "alertOnExit", g.isAlertOnExit(),
                "active", g.isActive());
    }
}
