package dev.atok.server.drawing;

import dev.atok.server.shared.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class DrawingController {

    private final DrawingService drawings;

    public DrawingController(DrawingService drawings) {
        this.drawings = drawings;
    }

    @GetMapping("/api/drawings")
    public List<Map<String, Object>> list(CurrentUser user) {
        return drawings.list(user);
    }

    @PostMapping("/api/drawings")
    public Map<String, Object> create(CurrentUser user, @RequestBody DrawingService.DrawingRequest request) {
        return drawings.create(user, request);
    }

    @PutMapping("/api/drawings/{id}")
    public Map<String, Object> update(CurrentUser user, @PathVariable String id, @RequestBody DrawingService.DrawingRequest request) {
        return drawings.update(user, id, request);
    }

    @DeleteMapping("/api/drawings/{id}")
    public Map<String, Object> delete(CurrentUser user, @PathVariable String id) {
        return drawings.delete(user, id);
    }

    /** Style as OGC SLD 1.1 / SE for AYDES GeoServer. */
    @GetMapping(path = "/api/drawings/{id}/sld", produces = MediaType.APPLICATION_XML_VALUE)
    public String sld(@PathVariable String id) {
        return drawings.sld(id);
    }
}
