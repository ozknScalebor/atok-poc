package dev.atok.server.interop;

import dev.atok.contracts.outbound.ProductEnvelope;
import dev.atok.server.drawing.DrawingRepository;
import dev.atok.server.drawing.DrawingService;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.geo.GeoUtils;
import dev.atok.server.symbol.SymbolRepositories.SymbolPlacementRepository;
import dev.atok.server.symbol.SymbolService;
import dev.atok.server.task.TaskRepository;
import dev.atok.server.task.TaskService;
import dev.atok.server.tracking.GeofenceService;
import dev.atok.server.tracking.PositionRecord;
import dev.atok.server.tracking.TrackingService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data ATOK serves to AYDES (and other authorised systems): OGC API Features style collections in GeoJSON
 * (RFC 7946, CRS84) and SERVE-mode products. Production adds WMS 1.3.0 / WFS 2.0 through GeoServer on PostGIS.
 */
@RestController
@RequestMapping("/ogc")
public class OgcController {

    private static final List<String> COLLECTIONS = List.of("personnel-locations", "drawings", "symbols", "geofences", "tasks");

    private final TrackingService tracking;
    private final DrawingRepository drawings;
    private final DrawingService drawingService;
    private final SymbolPlacementRepository symbols;
    private final GeofenceService geofences;
    private final TaskRepository tasks;
    private final ProductFactory factory;
    private final OutboundService outbound;
    private final ReferenceDataService reference;
    private final Clock clock;

    public OgcController(TrackingService tracking, DrawingRepository drawings, DrawingService drawingService,
                         SymbolPlacementRepository symbols, GeofenceService geofences, TaskRepository tasks,
                         ProductFactory factory, OutboundService outbound, ReferenceDataService reference, Clock clock) {
        this.tracking = tracking;
        this.drawings = drawings;
        this.drawingService = drawingService;
        this.symbols = symbols;
        this.geofences = geofences;
        this.tasks = tasks;
        this.factory = factory;
        this.outbound = outbound;
        this.reference = reference;
        this.clock = clock;
    }

    @GetMapping("/collections")
    public Map<String, Object> collections() {
        return Map.of("collections", COLLECTIONS.stream().map(id -> Map.of("id", id,
                "crs", List.of("http://www.opengis.net/def/crs/OGC/1.3/CRS84"),
                "links", List.of(Map.of("rel", "items", "type", "application/geo+json", "href", "/ogc/collections/" + id + "/items"))))
                .toList());
    }

    @GetMapping(path = "/collections/{id}/items", produces = {"application/geo+json", MediaType.APPLICATION_JSON_VALUE})
    public Map<String, Object> items(@PathVariable String id, @RequestParam(defaultValue = "10000") int limit) {
        Instant now = clock.instant();
        List<Map<String, Object>> features = switch (id) {
            case "personnel-locations" -> tracking.allLatest().stream().limit(limit).map(r -> {
                Map<String, Object> v = tracking.view(r, now);
                return feature(r.personnelId(), GeoUtils.pointJson(r.lon(), r.lat()), v);
            }).toList();
            case "drawings" -> drawings.findByStatusAndSharedTrue("ACTIVE").stream().limit(limit).map(d -> {
                Map<String, Object> v = drawingService.view(d);
                Object geometry = v.remove("geometry");
                @SuppressWarnings("unchecked") Map<String, Object> g = (Map<String, Object>) geometry;
                return feature(d.getId(), g, v);
            }).toList();
            case "symbols" -> symbols.findByStatus("ACTIVE").stream().limit(limit)
                    .map(s -> feature(s.getId(), GeoUtils.pointJson(s.getLon(), s.getLat()), SymbolService.view(s))).toList();
            case "geofences" -> geofences.list().stream().limit(limit).map(g -> {
                Map<String, Object> v = new LinkedHashMap<>(g);
                @SuppressWarnings("unchecked") Map<String, Object> geometry = (Map<String, Object>) v.remove("geometry");
                return feature((String) g.get("id"), geometry, v);
            }).toList();
            case "tasks" -> tasks.findAllByOrderByUpdatedAtDesc().stream().filter(t -> t.getLat() != null).limit(limit)
                    .map(t -> feature(t.getId(), GeoUtils.pointJson(t.getLon(), t.getLat()), TaskService.view(t))).toList();
            default -> throw ApiException.notFound("Collection " + id);
        };
        return Map.of("type", "FeatureCollection", "features", features, "numberReturned", features.size(),
                "timeStamp", now.toString());
    }

    /** SERVE product: current locations in the contract envelope (not copied to AYDES, EK-1 C.2). */
    @GetMapping(path = "/products/current-location", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> currentLocation() {
        Instant now = clock.instant();
        ProductEnvelope env = factory.currentLocation(tracking.allLatest(), r -> tracking.isOnline(r, now),
                reference.defaultIncidentId());
        return ResponseEntity.ok(outbound.toJson(env));
    }

    @GetMapping(path = "/products/location-history/{personnelId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> locationHistory(@PathVariable String personnelId,
                                                  @RequestParam(required = false) Instant from,
                                                  @RequestParam(required = false) Instant to) {
        List<PositionRecord> track = tracking.historyOf(personnelId, from, to);
        if (track.size() < 2) {
            throw ApiException.notFound("Track with at least two positions");
        }
        return ResponseEntity.ok(outbound.toJson(factory.locationHistory(personnelId, track, reference.defaultIncidentId())));
    }

    private static Map<String, Object> feature(String id, Map<String, Object> geometry, Map<String, Object> props) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("type", "Feature");
        f.put("id", id);
        f.put("geometry", geometry);
        f.put("properties", props);
        return f;
    }
}
