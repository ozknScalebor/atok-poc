package dev.atok.server.interop;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Transactional outbox row: a product prepared for AYDES, stored in the same transaction as the change that
 * produced it. In DRY_RUN mode it is validated and held, never sent.
 */
@Entity
@Table(name = "atok_outbound_product", indexes = {
    @Index(name = "ix_outbound_status", columnList = "status, createdAt"),
    @Index(name = "ix_outbound_type", columnList = "productType, createdAt")})
public class OutboundProduct {

    public enum Status { PREPARED, HELD_DRY_RUN, SENT, REJECTED, FAILED, INVALID }

    @Id
    private String id;
    private String productType;
    private String productId;
    private String commonIncidentId;
    private long productVersion;
    private String lifecycleStatus;
    @Enumerated(EnumType.STRING)
    private Status status;
    @Column(length = 1_000_000)
    private String payloadJson;
    @Column(length = 4000)
    private String errors;
    private int attempts;
    private Instant createdAt;
    private Instant sentAt;

    protected OutboundProduct() {
    }

    public OutboundProduct(String id, String productType, String productId, String commonIncidentId, long productVersion,
                           String lifecycleStatus, Status status, String payloadJson, String errors, Instant createdAt) {
        this.id = id;
        this.productType = productType;
        this.productId = productId;
        this.commonIncidentId = commonIncidentId;
        this.productVersion = productVersion;
        this.lifecycleStatus = lifecycleStatus;
        this.status = status;
        this.payloadJson = payloadJson;
        this.errors = errors;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getProductType() { return productType; }
    public String getProductId() { return productId; }
    public String getCommonIncidentId() { return commonIncidentId; }
    public long getProductVersion() { return productVersion; }
    public String getLifecycleStatus() { return lifecycleStatus; }
    public Status getStatus() { return status; }
    public void setStatus(Status v) { status = v; }
    public String getPayloadJson() { return payloadJson; }
    public String getErrors() { return errors; }
    public void setErrors(String v) { errors = v; }
    public int getAttempts() { return attempts; }
    public void incAttempts() { attempts++; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant v) { sentAt = v; }
}
