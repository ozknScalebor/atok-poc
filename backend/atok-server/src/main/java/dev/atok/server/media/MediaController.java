package dev.atok.server.media;

import dev.atok.server.shared.CurrentUser;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

@RestController
public class MediaController {

    private final MediaService media;

    public MediaController(MediaService media) {
        this.media = media;
    }

    /** Multipart upload; lat/lon/capturedAt carry the geotag and time stamp (TİD). */
    @PostMapping(path = "/api/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(CurrentUser user, @RequestPart("file") MultipartFile file,
                                      @RequestParam(required = false) Double lat,
                                      @RequestParam(required = false) Double lon,
                                      @RequestParam(required = false) Instant capturedAt) throws IOException {
        return media.upload(user, file, lat, lon, capturedAt);
    }

    @GetMapping("/api/media/{id}")
    public ResponseEntity<InputStreamResource> download(@PathVariable String id) throws IOException {
        MediaItem m = media.get(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(m.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + m.getId() + "\"")
                .contentLength(m.getSizeBytes())
                .body(new InputStreamResource(media.open(m)));
    }

    @GetMapping("/api/media/{id}/meta")
    public Map<String, Object> meta(@PathVariable String id) {
        return MediaService.view(media.get(id));
    }
}
