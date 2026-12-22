package dev.atok.server.interop;

import dev.atok.contracts.outbound.AccessClass;
import dev.atok.contracts.outbound.LifecycleStatus;
import dev.atok.contracts.outbound.ProductEnvelope;
import dev.atok.contracts.outbound.ProductType;
import dev.atok.server.drawing.Drawing;
import dev.atok.server.drawing.DrawingService;
import dev.atok.server.media.MediaItem;
import dev.atok.server.shared.geo.GeoUtils;
import dev.atok.server.symbol.SymbolPlacement;
import dev.atok.server.task.TaskItem;
import dev.atok.server.tracking.GeofenceAlert;
import dev.atok.server.tracking.PositionRecord;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Maps ATOK domain objects to the AYDES product formats in atok-contracts. */
@Component
public class ProductFactory {

    private final DrawingService drawings;
    private final Clock clock;

    public ProductFactory(DrawingService drawings, Clock clock) {
        this.drawings = drawings;
        this.clock = clock;
    }

    public ProductEnvelope symbol(SymbolPlacement p, LifecycleStatus lifecycle) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("symbolCode", p.getSymbolCode());
        props.put("symbolSetVersion", p.getSymbolSetVersion());
        props.put("label", p.getLabel());
        props.put("rotationDeg", p.getRotationDeg());
        props.put("status", p.getStatus());
        props.put("updatedBy", p.getUpdatedBy());
        props.put("updatedAt", p.getUpdatedAt().toString());
        return envelope(ProductType.SYMBOL, p.getId(), p.getIncidentId(), p.getVersion(), lifecycle, AccessClass.RESTRICTED,
                feature(p.getId(), GeoUtils.pointJson(p.getLon(), p.getLat()), props));
    }

    public ProductEnvelope drawing(Drawing d, LifecycleStatus lifecycle) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("drawingKind", d.getKind());
        props.put("name", d.getName());
        props.put("style", portableStyle(drawings.parse(d.getStyleJson())));
        props.put("sourceParameters", drawings.parse(d.getSourceParametersJson()));
        return envelope(ProductType.TACTICAL_DRAWING, d.getId(), d.getIncidentId(), d.getVersion(), lifecycle,
                AccessClass.RESTRICTED, feature(d.getId(), drawings.parse(d.getGeometryJson()), props));
    }

    public ProductEnvelope task(TaskItem t, LifecycleStatus lifecycle) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("taskId", t.getId());
        p.put("taskType", t.getTaskType());
        p.put("masterSystem", t.getMasterSystem());
        p.put("sourceSystem", t.getSourceSystem());
        p.put("sourceId", t.getSourceId());
        p.put("title", t.getTitle());
        p.put("description", t.getDescription());
        p.put("status", t.getStatus());
        Map<String, Object> assignee = new HashMap<>();
        assignee.put("personnelId", t.getAssigneePersonnelId());
        assignee.put("teamId", t.getAssigneeTeamId());
        p.put("assignee", assignee);
        p.put("location", t.getLat() == null ? null : GeoUtils.pointJson(t.getLon(), t.getLat()));
        p.put("createdAt", t.getCreatedAt().toString());
        p.put("updatedAt", t.getUpdatedAt().toString());
        return envelope(ProductType.TASK, t.getId(), t.getIncidentId(), t.getVersion(), lifecycle, AccessClass.RESTRICTED, p);
    }

    public ProductEnvelope geofenceAlert(GeofenceAlert a) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("alertId", a.getId());
        props.put("geofenceId", a.getGeofenceId());
        props.put("geofenceName", a.getGeofenceName());
        props.put("personnelId", a.getPersonnelId());
        props.put("transition", a.getTransition());
        props.put("occurredAt", a.getOccurredAt().toString());
        return envelope(ProductType.GEOFENCE_ALERT, a.getId(), a.getIncidentId(), 1, LifecycleStatus.CREATED,
                AccessClass.RESTRICTED, feature(a.getId(), GeoUtils.pointJson(a.getLon(), a.getLat()), props));
    }

    public ProductEnvelope media(MediaItem m) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("mediaId", m.getId());
        p.put("contentType", m.getContentType());
        p.put("sizeBytes", m.getSizeBytes());
        p.put("sha256", m.getSha256());
        p.put("capturedAt", m.getCapturedAt() == null ? null : m.getCapturedAt().toString());
        p.put("location", m.getLat() == null || m.getLon() == null ? null : GeoUtils.pointJson(m.getLon(), m.getLat()));
        p.put("accessUrl", "/api/media/" + m.getId());
        p.put("uploadedBy", m.getOwnerId());
        p.put("uploadedAt", m.getUploadedAt().toString());
        return envelope(ProductType.MEDIA, m.getId(), m.getIncidentId(), 1, LifecycleStatus.CREATED, AccessClass.CONFIDENTIAL, p);
    }

    public ProductEnvelope analysis(String id, Map<String, Object> payload, String incidentId) {
        return envelope(ProductType.ANALYSIS_RESULT, id, incidentId, 1, LifecycleStatus.CREATED, AccessClass.INTERNAL, payload);
    }

    public ProductEnvelope operationSummary(String id, String incidentId, Map<String, Object> payload) {
        return envelope(ProductType.OPERATION_SUMMARY, id, incidentId, 1, LifecycleStatus.CREATED, AccessClass.INTERNAL, payload);
    }

    public ProductEnvelope currentLocation(List<PositionRecord> positions, Predicate<PositionRecord> online, String incidentId) {
        List<Map<String, Object>> features = new ArrayList<>();
        for (PositionRecord r : positions) {
            Map<String, Object> props = new LinkedHashMap<>();
            props.put("personnelId", r.personnelId());
            props.put("callSign", r.callSign());
            props.put("institutionId", r.institutionId());
            props.put("teamId", r.teamId());
            props.put("online", online.test(r));
            props.put("accuracyM", r.accuracyM());
            props.put("recordedAt", r.recordedAt().toString());
            features.add(feature(r.personnelId(), GeoUtils.pointJson(r.lon(), r.lat()), props));
        }
        Instant now = clock.instant();
        return envelope(ProductType.CURRENT_LOCATION, "loc-snapshot-" + now.toEpochMilli(), incidentId, 1,
                LifecycleStatus.CREATED, AccessClass.RESTRICTED, Map.of("type", "FeatureCollection", "features", features));
    }

    public ProductEnvelope locationHistory(String personnelId, List<PositionRecord> track, String incidentId) {
        if (track.size() < 2) {
            throw new IllegalArgumentException("A track needs at least two positions");
        }
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("personnelId", personnelId);
        props.put("from", track.getFirst().recordedAt().toString());
        props.put("to", track.getLast().recordedAt().toString());
        props.put("timestamps", track.stream().map(r -> r.recordedAt().toString()).toList());
        Map<String, Object> geometry = Map.of("type", "LineString",
                "coordinates", track.stream().map(r -> List.of(r.lon(), r.lat())).toList());
        return envelope(ProductType.LOCATION_HISTORY, "track-" + personnelId, incidentId, 1, LifecycleStatus.CREATED,
                AccessClass.RESTRICTED, feature("track-" + personnelId, geometry, props));
    }

    private ProductEnvelope envelope(ProductType type, String id, String incidentId, long version, LifecycleStatus lifecycle,
                                     AccessClass access, Map<String, Object> payload) {
        return ProductEnvelope.of(type, id, incidentId, Math.max(1, version), lifecycle, access, clock.instant(), payload);
    }

    private static Map<String, Object> feature(String id, Map<String, Object> geometry, Map<String, Object> props) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("type", "Feature");
        f.put("id", id);
        f.put("geometry", geometry);
        f.put("properties", props);
        return f;
    }

    /** Keeps only the style keys AYDES understands (same keys exported to SLD). */
    private static Map<String, Object> portableStyle(Map<String, Object> style) {
        Map<String, Object> s = new LinkedHashMap<>();
        if (style == null) {
            return s;
        }
        for (String k : List.of("strokeColor", "strokeWidth", "strokeDash", "fillColor", "fillOpacity", "text", "fontSize")) {
            if (style.get(k) != null) {
                s.put(k, style.get(k));
            }
        }
        return s;
    }
}
