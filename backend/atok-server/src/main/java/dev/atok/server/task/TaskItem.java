package dev.atok.server.task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** A task. sourceSystem + sourceId is unique, which prevents duplicate tasks across ATOK and AYDES (EK-1 C.5). */
@Entity
@Table(name = "atok_task", indexes = {
    @Index(name = "ux_task_source", columnList = "sourceSystem, sourceId", unique = true),
    @Index(name = "ix_task_assignee", columnList = "assigneePersonnelId"),
    @Index(name = "ix_task_team", columnList = "assigneeTeamId")})
public class TaskItem {

    public static final java.util.List<String> STATUSES = java.util.List.of("NEW", "ASSIGNED", "IN_PROGRESS", "DONE", "CANCELLED");

    @Id
    private String id;
    private String incidentId;
    private String taskType;
    private String title;
    @Column(length = 4000)
    private String description;
    private String status;
    private String assigneePersonnelId;
    private String assigneeTeamId;
    private Double lat;
    private Double lon;
    private String masterSystem;
    private String sourceSystem;
    private String sourceId;
    private long version;
    private String createdBy;
    private Instant createdAt;
    private Instant updatedAt;

    protected TaskItem() {
    }

    public TaskItem(String id, String incidentId, String taskType, String title, String description, String masterSystem,
                    String sourceSystem, String sourceId, String createdBy, Instant now) {
        this.id = id;
        this.incidentId = incidentId;
        this.taskType = taskType;
        this.title = title;
        this.description = description;
        this.masterSystem = masterSystem;
        this.sourceSystem = sourceSystem;
        this.sourceId = sourceId;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
        this.status = "NEW";
        this.version = 1;
    }

    public void touch(Instant now) {
        updatedAt = now;
        version++;
    }

    public String getId() { return id; }
    public String getIncidentId() { return incidentId; }
    public String getTaskType() { return taskType; }
    public String getTitle() { return title; }
    public void setTitle(String v) { title = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { description = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { status = v; }
    public String getAssigneePersonnelId() { return assigneePersonnelId; }
    public void setAssigneePersonnelId(String v) { assigneePersonnelId = v; }
    public String getAssigneeTeamId() { return assigneeTeamId; }
    public void setAssigneeTeamId(String v) { assigneeTeamId = v; }
    public Double getLat() { return lat; }
    public void setLat(Double v) { lat = v; }
    public Double getLon() { return lon; }
    public void setLon(Double v) { lon = v; }
    public String getMasterSystem() { return masterSystem; }
    public String getSourceSystem() { return sourceSystem; }
    public String getSourceId() { return sourceId; }
    public long getVersion() { return version; }
    public void setVersion(long v) { version = v; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant v) { updatedAt = v; }
}
