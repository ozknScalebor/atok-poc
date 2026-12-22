package dev.atok.server.symbol;

import dev.atok.contracts.outbound.LifecycleStatus;
import dev.atok.server.interop.ReferenceDataService;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.events.DomainEvents.SymbolChanged;
import dev.atok.server.shared.realtime.RealtimeHub;
import dev.atok.server.symbol.SymbolRepositories.SymbolHistoryRepository;
import dev.atok.server.symbol.SymbolRepositories.SymbolPlacementRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SymbolService {

    private final SymbolPlacementRepository placements;
    private final SymbolHistoryRepository history;
    private final ReferenceDataService reference;
    private final RealtimeHub hub;
    private final ApplicationEventPublisher events;
    private final ObjectMapper mapper;
    private final Clock clock;

    public SymbolService(SymbolPlacementRepository placements, SymbolHistoryRepository history,
                         ReferenceDataService reference, RealtimeHub hub, ApplicationEventPublisher events,
                         ObjectMapper mapper, Clock clock) {
        this.placements = placements;
        this.history = history;
        this.reference = reference;
        this.hub = hub;
        this.events = events;
        this.mapper = mapper;
        this.clock = clock;
    }

    public record PlacementRequest(String symbolCode, Double lat, Double lon, String label, Double rotationDeg, String incidentId) {
    }

    @Transactional
    public Map<String, Object> create(CurrentUser user, PlacementRequest req) {
        if (req.symbolCode() == null || req.lat() == null || req.lon() == null) {
            throw ApiException.badRequest("SYMBOL_INVALID", "symbolCode, lat and lon are required");
        }
        if (!reference.isKnownSymbol(req.symbolCode())) {
            throw ApiException.badRequest("SYMBOL_UNKNOWN", "Symbol " + req.symbolCode() + " is not in the AFAD symbol set");
        }
        String setVersion = reference.symbolSet().map(s -> s.version()).orElse("unknown");
        SymbolPlacement p = placements.save(new SymbolPlacement(Ids.newId("sym"),
                req.incidentId() == null ? reference.defaultIncidentId() : req.incidentId(), req.symbolCode(), setVersion,
                req.lat(), req.lon(), req.label(), req.rotationDeg() == null ? 0 : req.rotationDeg(), user.id(), clock.instant()));
        return changed(p, "CREATED", LifecycleStatus.CREATED, user.id());
    }

    @Transactional
    public Map<String, Object> update(CurrentUser user, String id, PlacementRequest req) {
        SymbolPlacement p = active(id);
        boolean moved = req.lat() != null && req.lon() != null && (req.lat() != p.getLat() || req.lon() != p.getLon());
        if (req.lat() != null) {
            p.setLat(req.lat());
        }
        if (req.lon() != null) {
            p.setLon(req.lon());
        }
        if (req.label() != null) {
            p.setLabel(req.label());
        }
        if (req.rotationDeg() != null) {
            p.setRotationDeg(((req.rotationDeg() % 360) + 360) % 360);
        }
        p.touch(user.id(), clock.instant());
        return changed(p, moved ? "MOVED" : "UPDATED", LifecycleStatus.UPDATED, user.id());
    }

    @Transactional
    public Map<String, Object> delete(CurrentUser user, String id) {
        SymbolPlacement p = active(id);
        p.setStatus("DELETED");
        p.touch(user.id(), clock.instant());
        return changed(p, "DELETED", LifecycleStatus.DELETED, user.id());
    }

    public List<Map<String, Object>> list() {
        return placements.findByStatus("ACTIVE").stream().map(SymbolService::view).toList();
    }

    public List<Map<String, Object>> history(String id) {
        return history.findByPlacementIdOrderByVersionAsc(id).stream().map(h -> Map.<String, Object>of(
                "version", h.getVersion(), "action", h.getAction(), "actor", h.getActor(), "at", h.getAt().toString(),
                "snapshot", h.getSnapshot())).toList();
    }

    private SymbolPlacement active(String id) {
        SymbolPlacement p = placements.findById(id).orElseThrow(() -> ApiException.notFound("Symbol"));
        if (!"ACTIVE".equals(p.getStatus())) {
            throw ApiException.conflict("SYMBOL_DELETED", "Symbol was deleted");
        }
        return p;
    }

    private Map<String, Object> changed(SymbolPlacement p, String action, LifecycleStatus lifecycle, String actor) {
        Map<String, Object> view = view(p);
        Instant now = clock.instant();
        history.save(new SymbolHistory(Ids.newId("symh"), p.getId(), p.getVersion(), action, mapper.writeValueAsString(view), actor, now));
        hub.toOps("symbol", view);
        events.publishEvent(new SymbolChanged(p.getId(), lifecycle));
        return view;
    }

    public static Map<String, Object> view(SymbolPlacement p) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", p.getId());
        v.put("incidentId", p.getIncidentId());
        v.put("symbolCode", p.getSymbolCode());
        v.put("symbolSetVersion", p.getSymbolSetVersion());
        v.put("lat", p.getLat());
        v.put("lon", p.getLon());
        v.put("label", p.getLabel());
        v.put("rotationDeg", p.getRotationDeg());
        v.put("status", p.getStatus());
        v.put("version", p.getVersion());
        v.put("updatedBy", p.getUpdatedBy());
        v.put("updatedAt", p.getUpdatedAt().toString());
        return v;
    }
}
