package dev.atok.server.identity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** A paired mobile device. Pairing a new device beyond the limit needs AYM approval. */
@Entity
@Table(name = "atok_device", indexes = @Index(name = "ix_device_user", columnList = "userId"))
public class Device {

    public enum Status { PENDING, APPROVED, REVOKED }

    @Id
    private String id;
    private String userId;
    private String deviceId;
    private String platform;
    private String model;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Instant createdAt;
    private Instant decidedAt;
    private String decidedBy;
    private Instant lastSeenAt;

    protected Device() {
    }

    public Device(String id, String userId, String deviceId, String platform, String model, Status status, Instant now) {
        this.id = id;
        this.userId = userId;
        this.deviceId = deviceId;
        this.platform = platform;
        this.model = model;
        this.status = status;
        this.createdAt = now;
        this.lastSeenAt = now;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getDeviceId() { return deviceId; }
    public String getPlatform() { return platform; }
    public String getModel() { return model; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getDecidedBy() { return decidedBy; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant v) { lastSeenAt = v; }

    public void decide(Status newStatus, String by, Instant at) {
        this.status = newStatus;
        this.decidedBy = by;
        this.decidedAt = at;
    }
}
