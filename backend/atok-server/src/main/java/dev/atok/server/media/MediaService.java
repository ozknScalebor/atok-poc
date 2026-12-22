package dev.atok.server.media;

import dev.atok.server.interop.ReferenceDataService;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.events.DomainEvents.MediaUploaded;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Service
public class MediaService {

    private static final Set<String> ALLOWED_PREFIXES = Set.of("image/", "video/", "audio/", "application/pdf",
            "application/vnd.openxmlformats", "application/msword", "text/plain");

    private final MediaRepository media;
    private final BlobStore blobs;
    private final MalwareScanner scanner;
    private final ReferenceDataService reference;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public MediaService(MediaRepository media, BlobStore blobs, MalwareScanner scanner, ReferenceDataService reference,
                        ApplicationEventPublisher events, Clock clock) {
        this.media = media;
        this.blobs = blobs;
        this.scanner = scanner;
        this.reference = reference;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public Map<String, Object> upload(CurrentUser user, MultipartFile file, Double lat, Double lon, Instant capturedAt)
            throws IOException {
        String type = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
        if (ALLOWED_PREFIXES.stream().noneMatch(type::startsWith)) {
            throw ApiException.badRequest("MEDIA_TYPE_NOT_ALLOWED", "Content type " + type + " is not allowed");
        }
        byte[] bytes = file.getBytes();
        if (!scanner.isClean(bytes.length > 64 ? java.util.Arrays.copyOf(bytes, 64) : bytes, type)) {
            throw ApiException.badRequest("MEDIA_REJECTED", "File failed the malware check");
        }
        String id = Ids.newId("med");
        String key = id.substring(4, 6) + "/" + id;
        blobs.put(key, new ByteArrayInputStream(bytes));
        MediaItem m = media.save(new MediaItem(id, user.id(), file.getOriginalFilename(), type, bytes.length, sha256(bytes),
                key, lat, lon, capturedAt, clock.instant(), reference.defaultIncidentId()));
        events.publishEvent(new MediaUploaded(m.getId()));
        return view(m);
    }

    public MediaItem get(String id) {
        return media.findById(id).orElseThrow(() -> ApiException.notFound("Media"));
    }

    public InputStream open(MediaItem m) throws IOException {
        return blobs.get(m.getStorageKey());
    }

    public static Map<String, Object> view(MediaItem m) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", m.getId());
        v.put("fileName", m.getFileName());
        v.put("contentType", m.getContentType());
        v.put("sizeBytes", m.getSizeBytes());
        v.put("sha256", m.getSha256());
        v.put("lat", m.getLat());
        v.put("lon", m.getLon());
        v.put("capturedAt", m.getCapturedAt() == null ? null : m.getCapturedAt().toString());
        v.put("uploadedAt", m.getUploadedAt().toString());
        v.put("url", "/api/media/" + m.getId());
        return v;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
