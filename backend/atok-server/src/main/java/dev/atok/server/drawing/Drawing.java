package dev.atok.server.drawing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** A tactical drawing: explicit GeoJSON geometry + portable style + the parameters it was built from. */
@Entity
@Table(name = "atok_drawing")
public class Drawing {

    @Id
    private String id;
    private String incidentId;
    private String name;
    private String kind;
    @Column(length = 500_000)
    private String geometryJson;
    @Column(length = 4000)
    private String styleJson;
    @Column(length = 4000)
    private String sourceParametersJson;
    private boolean shared = true;
    private String status = "ACTIVE";
    private long version = 1;
    private String createdBy;
    private String updatedBy;
    private Instant updatedAt;

    protected Drawing() {
    }

    public Drawing(String id, String incidentId, String createdBy, Instant now) {
        this.id = id;
        this.incidentId = incidentId;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
        this.updatedAt = now;
    }

    public void touch(String by, Instant now) {
        updatedBy = by;
        updatedAt = now;
        version++;
    }

    public String getId() { return id; }
    public String getIncidentId() { return incidentId; }
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public String getKind() { return kind; }
    public void setKind(String v) { kind = v; }
    public String getGeometryJson() { return geometryJson; }
    public void setGeometryJson(String v) { geometryJson = v; }
    public String getStyleJson() { return styleJson; }
    public void setStyleJson(String v) { styleJson = v; }
    public String getSourceParametersJson() { return sourceParametersJson; }
    public void setSourceParametersJson(String v) { sourceParametersJson = v; }
    public boolean isShared() { return shared; }
    public void setShared(boolean v) { shared = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { status = v; }
    public long getVersion() { return version; }
    public String getCreatedBy() { return createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
}
