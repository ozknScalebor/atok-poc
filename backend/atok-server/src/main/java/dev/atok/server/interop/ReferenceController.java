package dev.atok.server.interop;

import dev.atok.contracts.inbound.AydesIncident;
import dev.atok.contracts.inbound.AydesInstitution;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** AYDES reference data as the apps see it: served from ATOK's cache, flagged when stale. */
@RestController
public class ReferenceController {

    private final ReferenceDataService reference;
    private final AydesGateway aydes;

    public ReferenceController(ReferenceDataService reference, AydesGateway aydes) {
        this.reference = reference;
        this.aydes = aydes;
    }

    @GetMapping("/api/incidents")
    public List<AydesIncident> incidents() {
        return reference.incidents();
    }

    @GetMapping("/api/reference/institutions")
    public Collection<AydesInstitution> institutions() {
        return reference.institutions().values();
    }

    @GetMapping("/api/reference/layers")
    public List<String> layers() {
        return ReferenceDataService.LAYERS;
    }

    @GetMapping("/api/reference/layers/{id}")
    public ResponseEntity<Map<String, Object>> layer(@PathVariable String id) {
        if (!ReferenceDataService.LAYERS.contains(id)) {
            return ResponseEntity.notFound().build();
        }
        CachedLayer l = reference.layer(id);
        return ResponseEntity.ok()
                .header("X-Atok-Synced-At", l.syncedAt().toString())
                .header("X-Atok-Stale", String.valueOf(l.stale()))
                .body(l.data());
    }

    @GetMapping("/api/reference/geocode")
    public List<Map<String, Object>> geocode(@RequestParam String q) {
        return aydes.geocode(q);
    }

    @GetMapping("/api/reference/route")
    public Map<String, Object> route(@RequestParam double fromLon, @RequestParam double fromLat,
                                     @RequestParam double toLon, @RequestParam double toLat) {
        return aydes.route(fromLon, fromLat, toLon, toLat);
    }
}
