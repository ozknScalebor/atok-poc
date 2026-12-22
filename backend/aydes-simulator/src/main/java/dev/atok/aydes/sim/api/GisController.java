package dev.atok.aydes.sim.api;

import dev.atok.aydes.sim.data.SimDataStore;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Simulated AYDES GIS service in the shape of OGC API Features (collections / items, GeoJSON RFC 7946).
 * The real AYDES also offers WMS 1.3.0 / WFS 2.0 through GeoServer (EK-1 C.6).
 */
@RestController
@RequestMapping("/gis/v1")
public class GisController {

    private final SimDataStore store;

    public GisController(SimDataStore store) {
        this.store = store;
    }

    @GetMapping("/collections")
    public Map<String, Object> collections() {
        List<Map<String, Object>> list = store.layers().keySet().stream()
                .map(id -> Map.<String, Object>of("id", id, "title", id, "crs", List.of("http://www.opengis.net/def/crs/OGC/1.3/CRS84"),
                        "links", List.of(Map.of("rel", "items", "href", "/gis/v1/collections/" + id + "/items"))))
                .toList();
        return Map.of("collections", list);
    }

    @GetMapping("/collections/{id}/items")
    public ResponseEntity<Map<String, Object>> items(@PathVariable String id) {
        return ResponseEntity.ofNullable(store.layers().get(id));
    }

    @GetMapping("/geocode")
    public List<Map<String, Object>> geocode(@RequestParam String q, @RequestParam(defaultValue = "10") int limit) {
        String needle = q.toLowerCase(Locale.forLanguageTag("tr"));
        return store.addresses().stream()
                .filter(a -> ((String) a.get("label")).toLowerCase(Locale.forLanguageTag("tr")).contains(needle))
                .limit(limit)
                .toList();
    }
}
