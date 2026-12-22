package dev.atok.server.notify;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** Notification content stays on the ATOK server; pushes only carry type and id. */
@Entity
@Table(name = "atok_notification", indexes = @Index(name = "ix_notification_user", columnList = "userId, createdAt"))
public class Notification {

    @Id
    private String id;
    private String userId;
    private String type;
    private String refId;
    @Column(length = 2000)
    private String params;
    private Instant createdAt;
    private Instant readAt;

    protected Notification() {
    }

    public Notification(String id, String userId, String type, String refId, String params, Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.refId = refId;
        this.params = params;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getType() { return type; }
    public String getRefId() { return refId; }
    public String getParams() { return params; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant v) { readAt = v; }
}
