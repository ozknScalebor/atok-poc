package dev.atok.server.messaging;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "atok_message_receipt", indexes = @Index(name = "ux_receipt", columnList = "messageId, userId", unique = true))
public class MessageReceipt {

    @Id
    private String id;
    private String messageId;
    private String userId;
    private Instant deliveredAt;
    private Instant readAt;

    protected MessageReceipt() {
    }

    public MessageReceipt(String id, String messageId, String userId) {
        this.id = id;
        this.messageId = messageId;
        this.userId = userId;
    }

    public String getMessageId() { return messageId; }
    public String getUserId() { return userId; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant v) { deliveredAt = v; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant v) { readAt = v; }
}
