package dev.atok.server.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** A chat message. clientMessageId makes retries from the offline outbox idempotent. */
@Entity
@Table(name = "atok_message", indexes = {
    @Index(name = "ix_message_conversation", columnList = "conversationId, createdAt"),
    @Index(name = "ux_message_client", columnList = "senderId, clientMessageId", unique = true)})
public class Message {

    public enum Kind { TEXT, IMAGE, AUDIO, VIDEO, DOCUMENT, LOCATION }

    @Id
    private String id;
    private String conversationId;
    private String senderId;
    private String senderName;
    private String clientMessageId;
    private String kind;
    @Column(length = 4000)
    private String body;
    private String mediaId;
    private Double lat;
    private Double lon;
    private Instant createdAt;
    private int recipientCount;
    private int deliveredCount;
    private int readCount;

    protected Message() {
    }

    public Message(String id, String conversationId, String senderId, String senderName, String clientMessageId, Kind kind,
                   String body, String mediaId, Double lat, Double lon, Instant createdAt, int recipientCount) {
        this.id = id;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.senderName = senderName;
        this.clientMessageId = clientMessageId;
        this.kind = kind.name();
        this.body = body;
        this.mediaId = mediaId;
        this.lat = lat;
        this.lon = lon;
        this.createdAt = createdAt;
        this.recipientCount = recipientCount;
    }

    /** SENT: stored on the server. DELIVERED: on every recipient device. READ: read by every recipient. */
    public String status() {
        if (recipientCount > 0 && readCount >= recipientCount) {
            return "READ";
        }
        if (recipientCount > 0 && deliveredCount >= recipientCount) {
            return "DELIVERED";
        }
        return "SENT";
    }

    public String getId() { return id; }
    public String getConversationId() { return conversationId; }
    public String getSenderId() { return senderId; }
    public String getSenderName() { return senderName; }
    public String getClientMessageId() { return clientMessageId; }
    public String getKind() { return kind; }
    public String getBody() { return body; }
    public String getMediaId() { return mediaId; }
    public Double getLat() { return lat; }
    public Double getLon() { return lon; }
    public Instant getCreatedAt() { return createdAt; }
    public int getRecipientCount() { return recipientCount; }
    public void incDelivered() { deliveredCount++; }
    public void incRead() { readCount++; }
}
