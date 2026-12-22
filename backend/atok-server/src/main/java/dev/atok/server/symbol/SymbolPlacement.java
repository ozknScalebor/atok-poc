package dev.atok.server.symbol;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "atok_symbol")
public class SymbolPlacement {

    @Id
    private String id;
    private String incidentId;
    private String symbolCode;
    private String symbolSetVersion;
    private double lat;
    private double lon;
    private String label;
    private double rotationDeg;
    private String status = "ACTIVE";
    private long version = 1;
    private String createdBy;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;

    protected SymbolPlacement() {
    }

    public SymbolPlacement(String id, String incidentId, String symbolCode, String symbolSetVersion, double lat, double lon,
                           String label, double rotationDeg, String by, Instant now) {
        this.id = id;
        this.incidentId = incidentId;
        this.symbolCode = symbolCode;
        this.symbolSetVersion = symbolSetVersion;
        this.lat = lat;
        this.lon = lon;
        this.label = label;
        this.rotationDeg = rotationDeg;
        this.createdBy = by;
        this.updatedBy = by;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void touch(String by, Instant now) {
        updatedBy = by;
        updatedAt = now;
        version++;
    }

    public String getId() { return id; }
    public String getIncidentId() { return incidentId; }
    public String getSymbolCode() { return symbolCode; }
    public String getSymbolSetVersion() { return symbolSetVersion; }
    public double getLat() { return lat; }
    public void setLat(double v) { lat = v; }
    public double getLon() { return lon; }
    public void setLon(double v) { lon = v; }
    public String getLabel() { return label; }
    public void setLabel(String v) { label = v; }
    public double getRotationDeg() { return rotationDeg; }
    public void setRotationDeg(double v) { rotationDeg = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { status = v; }
    public long getVersion() { return version; }
    public String getCreatedBy() { return createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
