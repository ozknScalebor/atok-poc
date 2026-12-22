package dev.atok.server.media;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Uploaded photo / video / audio / document with its geotag and capture time. */
@Entity
@Table(name = "atok_media")
public class MediaItem {

    @Id
    private String id;
    private String ownerId;
    private String fileName;
    private String contentType;
    private long sizeBytes;
    private String sha256;
    private String storageKey;
    private Double lat;
    private Double lon;
    private Instant capturedAt;
    private Instant uploadedAt;
    private String incidentId;

    protected MediaItem() {
    }

    public MediaItem(String id, String ownerId, String fileName, String contentType, long sizeBytes, String sha256,
                     String storageKey, Double lat, Double lon, Instant capturedAt, Instant uploadedAt, String incidentId) {
        this.id = id;
        this.ownerId = ownerId;
        this.fileName = fileName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
        this.storageKey = storageKey;
        this.lat = lat;
        this.lon = lon;
        this.capturedAt = capturedAt;
        this.uploadedAt = uploadedAt;
        this.incidentId = incidentId;
    }

    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getSha256() { return sha256; }
    public String getStorageKey() { return storageKey; }
    public Double getLat() { return lat; }
    public Double getLon() { return lon; }
    public Instant getCapturedAt() { return capturedAt; }
    public Instant getUploadedAt() { return uploadedAt; }
    public String getIncidentId() { return incidentId; }
}
