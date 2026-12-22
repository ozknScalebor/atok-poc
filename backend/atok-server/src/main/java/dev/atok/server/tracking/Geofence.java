package dev.atok.server.tracking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "atok_geofence")
public class Geofence {

    @Id
    private String id;
    private String name;
    private String incidentId;
    /** GeoJSON Polygon / MultiPolygon in OGC:CRS84. */
    @Column(length = 200_000)
    private String geometryJson;
    private boolean alertOnEnter = true;
    private boolean alertOnExit = true;
    private boolean active = true;
    private String createdBy;
    private Instant createdAt;

    protected Geofence() {
    }

    public Geofence(String id, String name, String incidentId, String geometryJson, boolean alertOnEnter,
                    boolean alertOnExit, String createdBy, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.incidentId = incidentId;
        this.geometryJson = geometryJson;
        this.alertOnEnter = alertOnEnter;
        this.alertOnExit = alertOnExit;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getIncidentId() { return incidentId; }
    public String getGeometryJson() { return geometryJson; }
    public boolean isAlertOnEnter() { return alertOnEnter; }
    public boolean isAlertOnExit() { return alertOnExit; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
