package dev.atok.server.drawing;

import dev.atok.contracts.outbound.LifecycleStatus;
import dev.atok.server.interop.ReferenceDataService;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.events.DomainEvents.DrawingChanged;
import dev.atok.server.shared.realtime.RealtimeHub;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tactical drawings. Shared drawings are pushed to every AYM screen as they change. */
@Service
public class DrawingService {

    public static final Set<String> KINDS = Set.of("POINT", "LINE", "POLYGON", "CIRCLE", "ELLIPSE", "ARROW", "FREEHAND", "TEXT");
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };

    private final DrawingRepository drawings;
    private final ReferenceDataService reference;
    private final RealtimeHub hub;
    private final ApplicationEventPublisher events;
    private final ObjectMapper mapper;
    private final Clock clock;

    public DrawingService(DrawingRepository drawings, ReferenceDataService reference, RealtimeHub hub,
                          ApplicationEventPublisher events, ObjectMapper mapper, Clock clock) {
        this.drawings = drawings;
        this.reference = reference;
        this.hub = hub;
        this.events = events;
        this.mapper = mapper;
        this.clock = clock;
    }

    public record DrawingRequest(String name, String kind, Map<String, Object> geometry, Map<String, Object> style,
                                 Map<String, Object> sourceParameters, Boolean shared, String incidentId) {
    }

    @Transactional
    public Map<String, Object> create(CurrentUser user, DrawingRequest req) {
        Drawing d = new Drawing(Ids.newId("drw"), req.incidentId() == null ? reference.defaultIncidentId() : req.incidentId(),
                user.id(), clock.instant());
        apply(d, req, true);
        drawings.save(d);
        return changed(d, LifecycleStatus.CREATED);
    }

    @Transactional
    public Map<String, Object> update(CurrentUser user, String id, DrawingRequest req) {
        Drawing d = active(id);
        apply(d, req, false);
        d.touch(user.id(), clock.instant());
        return changed(d, LifecycleStatus.UPDATED);
    }

    @Transactional
    public Map<String, Object> delete(CurrentUser user, String id) {
        Drawing d = active(id);
        d.setStatus("DELETED");
        d.touch(user.id(), clock.instant());
        return changed(d, LifecycleStatus.DELETED);
    }

    public List<Map<String, Object>> list(CurrentUser user) {
        return drawings.findVisible(user.id()).stream().map(this::view).toList();
    }

    public String sld(String id) {
        Drawing d = drawings.findById(id).orElseThrow(() -> ApiException.notFound("Drawing"));
        return SldExporter.export(d.getName(), d.getKind(), parse(d.getStyleJson()));
    }

    private void apply(Drawing d, DrawingRequest req, boolean creating) {
        if (creating || req.kind() != null) {
            if (req.kind() == null || !KINDS.contains(req.kind())) {
                throw ApiException.badRequest("DRAWING_KIND_INVALID", "kind must be one of " + KINDS);
            }
            d.setKind(req.kind());
        }
        if (creating || req.geometry() != null) {
            if (req.geometry() == null || !(req.geometry().get("type") instanceof String)) {
                throw ApiException.badRequest("GEOMETRY_REQUIRED", "GeoJSON geometry is required");
            }
            d.setGeometryJson(mapper.writeValueAsString(req.geometry()));
        }
        if (req.name() != null || creating) {
            d.setName(req.name() == null ? d.getKind() : req.name());
        }
        if (req.style() != null || creating) {
            d.setStyleJson(mapper.writeValueAsString(req.style() == null ? Map.of() : req.style()));
        }
        if (req.sourceParameters() != null) {
            d.setSourceParametersJson(mapper.writeValueAsString(req.sourceParameters()));
        }
        if (req.shared() != null) {
            d.setShared(req.shared());
        }
    }

    private Drawing active(String id) {
        Drawing d = drawings.findById(id).orElseThrow(() -> ApiException.notFound("Drawing"));
        if (!"ACTIVE".equals(d.getStatus())) {
            throw ApiException.conflict("DRAWING_DELETED", "Drawing was deleted");
        }
        return d;
    }

    private Map<String, Object> changed(Drawing d, LifecycleStatus lifecycle) {
        Map<String, Object> view = view(d);
        if (d.isShared()) {
            hub.toOps("drawing", view);
            events.publishEvent(new DrawingChanged(d.getId(), lifecycle));
        } else {
            hub.toUser(d.getCreatedBy(), "drawing", view);
        }
        return view;
    }

    public Map<String, Object> parse(String json) {
        return json == null ? null : mapper.readValue(json, MAP);
    }

    public Map<String, Object> view(Drawing d) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", d.getId());
        v.put("incidentId", d.getIncidentId());
        v.put("name", d.getName());
        v.put("kind", d.getKind());
        v.put("geometry", parse(d.getGeometryJson()));
        v.put("style", parse(d.getStyleJson()));
        v.put("sourceParameters", parse(d.getSourceParametersJson()));
        v.put("shared", d.isShared());
        v.put("status", d.getStatus());
        v.put("version", d.getVersion());
        v.put("updatedBy", d.getUpdatedBy());
        v.put("updatedAt", d.getUpdatedAt().toString());
        return v;
    }
}
