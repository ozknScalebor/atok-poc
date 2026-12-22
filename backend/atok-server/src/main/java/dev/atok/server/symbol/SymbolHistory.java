package dev.atok.server.symbol;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** Full lifecycle of a symbol is kept (TİD): one row per version with a snapshot. */
@Entity
@Table(name = "atok_symbol_history", indexes = @Index(name = "ix_symbol_history", columnList = "placementId, version"))
public class SymbolHistory {

    @Id
    private String id;
    private String placementId;
    private long version;
    private String action;
    @Column(length = 4000)
    private String snapshot;
    private String actor;
    private Instant at;

    protected SymbolHistory() {
    }

    public SymbolHistory(String id, String placementId, long version, String action, String snapshot, String actor, Instant at) {
        this.id = id;
        this.placementId = placementId;
        this.version = version;
        this.action = action;
        this.snapshot = snapshot;
        this.actor = actor;
        this.at = at;
    }

    public String getId() { return id; }
    public String getPlacementId() { return placementId; }
    public long getVersion() { return version; }
    public String getAction() { return action; }
    public String getSnapshot() { return snapshot; }
    public String getActor() { return actor; }
    public Instant getAt() { return at; }
}
