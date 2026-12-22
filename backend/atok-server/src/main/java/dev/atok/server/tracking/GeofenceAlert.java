package dev.atok.server.tracking;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "atok_geofence_alert", indexes = @Index(name = "ix_gfa_time", columnList = "occurredAt"))
public class GeofenceAlert {

    @Id
    private String id;
    private String geofenceId;
    private String geofenceName;
    private String incidentId;
    private String personnelId;
    private String personnelName;
    private String transition;
    private double lat;
    private double lon;
    private Instant occurredAt;

    protected GeofenceAlert() {
    }

    public GeofenceAlert(String id, Geofence fence, PositionRecord p, String transition) {
        this.id = id;
        this.geofenceId = fence.getId();
        this.geofenceName = fence.getName();
        this.incidentId = fence.getIncidentId();
        this.personnelId = p.personnelId();
        this.personnelName = p.displayName();
        this.transition = transition;
        this.lat = p.lat();
        this.lon = p.lon();
        this.occurredAt = p.recordedAt();
    }

    public String getId() { return id; }
    public String getGeofenceId() { return geofenceId; }
    public String getGeofenceName() { return geofenceName; }
    public String getIncidentId() { return incidentId; }
    public String getPersonnelId() { return personnelId; }
    public String getPersonnelName() { return personnelName; }
    public String getTransition() { return transition; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }
    public Instant getOccurredAt() { return occurredAt; }
}
