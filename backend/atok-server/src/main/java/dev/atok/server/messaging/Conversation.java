package dev.atok.server.messaging;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "atok_conversation", indexes = @Index(name = "ux_conversation_direct", columnList = "directKey", unique = true))
public class Conversation {

    public enum Type { DIRECT, GROUP }

    /** Conversations across institution groups wait for AYM approval (TİD). */
    public enum Status { ACTIVE, PENDING_APPROVAL, REJECTED }

    @Id
    private String id;
    @Enumerated(EnumType.STRING)
    private Type type;
    @Enumerated(EnumType.STRING)
    private Status status;
    private String title;
    private String directKey;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "atok_conversation_member", joinColumns = @JoinColumn(name = "conversation_id"),
            indexes = @Index(name = "ix_member_user", columnList = "member_id"))
    @Column(name = "member_id")
    private Set<String> members = new HashSet<>();
    private String createdBy;
    private Instant createdAt;
    private Instant lastMessageAt;

    protected Conversation() {
    }

    public Conversation(String id, Type type, Status status, String title, String directKey, Set<String> members,
                        String createdBy, Instant createdAt) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.title = title;
        this.directKey = directKey;
        this.members = new HashSet<>(members);
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.lastMessageAt = createdAt;
    }

    public String getId() { return id; }
    public Type getType() { return type; }
    public Status getStatus() { return status; }
    public void setStatus(Status v) { status = v; }
    public String getTitle() { return title; }
    public String getDirectKey() { return directKey; }
    public Set<String> getMembers() { return members; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(Instant v) { lastMessageAt = v; }
}
