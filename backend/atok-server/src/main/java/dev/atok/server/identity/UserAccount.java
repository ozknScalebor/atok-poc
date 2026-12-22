package dev.atok.server.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/**
 * Local mirror of an AYDES personnel record (cache copy with source id/version/sync time, EK-1 C.2) plus the
 * ATOK-owned account state: license, lockout and login history.
 */
@Entity
@Table(name = "atok_user", indexes = @Index(name = "ux_user_username", columnList = "username", unique = true))
public class UserAccount {

    public enum Status { ACTIVE, DISABLED, LICENSE_EXPIRED }

    @Id
    private String id;
    private String username;
    private String displayName;
    private String callSign;
    private String category;
    private String institutionId;
    private String teamId;
    private String phone;
    @Column(length = 1000)
    private String roles;
    @Enumerated(EnumType.STRING)
    private Status status = Status.ACTIVE;
    private Instant licenseExpiresAt;
    private boolean warned7Days;
    private boolean warned1Day;
    private int failedLogins;
    private Instant lockedUntil;
    private Instant lastLoginAt;
    private long sourceVersion;
    private Instant syncedAt;
    @Version
    private long rowVersion;

    protected UserAccount() {
    }

    public UserAccount(String id, String username) {
        this.id = id;
        this.username = username;
    }

    public boolean isExternal() {
        return category != null && !"AFAD_STAFF".equals(category);
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String v) { displayName = v; }
    public String getCallSign() { return callSign; }
    public void setCallSign(String v) { callSign = v; }
    public String getCategory() { return category; }
    public void setCategory(String v) { category = v; }
    public String getInstitutionId() { return institutionId; }
    public void setInstitutionId(String v) { institutionId = v; }
    public String getTeamId() { return teamId; }
    public void setTeamId(String v) { teamId = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { phone = v; }
    public java.util.List<String> getRoles() { return roles == null || roles.isBlank() ? java.util.List.of() : java.util.List.of(roles.split(",")); }
    public void setRoles(java.util.List<String> v) { roles = String.join(",", v); }
    public Status getStatus() { return status; }
    public void setStatus(Status v) { status = v; }
    public Instant getLicenseExpiresAt() { return licenseExpiresAt; }
    public void setLicenseExpiresAt(Instant v) { licenseExpiresAt = v; }
    public boolean isWarned7Days() { return warned7Days; }
    public void setWarned7Days(boolean v) { warned7Days = v; }
    public boolean isWarned1Day() { return warned1Day; }
    public void setWarned1Day(boolean v) { warned1Day = v; }
    public int getFailedLogins() { return failedLogins; }
    public void setFailedLogins(int v) { failedLogins = v; }
    public Instant getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(Instant v) { lockedUntil = v; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(Instant v) { lastLoginAt = v; }
    public long getSourceVersion() { return sourceVersion; }
    public void setSourceVersion(long v) { sourceVersion = v; }
    public Instant getSyncedAt() { return syncedAt; }
    public void setSyncedAt(Instant v) { syncedAt = v; }
}
