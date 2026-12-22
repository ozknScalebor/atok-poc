package dev.atok.server.identity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Settings the AYM changes at runtime (TİD: password policy, lockout, session timeout, location interval...). */
@Entity
@Table(name = "atok_settings")
public class SystemSettings {

    @Id
    private int id = 1;
    @Min(5) @Max(3600)
    private int locationIntervalSeconds = 60;
    @Min(1) @Max(10)
    private int maxDevicesPerUser = 1;
    @Min(1) @Max(365)
    private int externalLicenseDays = 30;
    @Min(3) @Max(20)
    private int maxFailedLogins = 5;
    @Min(1) @Max(1440)
    private int lockoutMinutes = 15;
    @Min(5) @Max(1440)
    private int sessionTimeoutMinutes = 480;
    @Min(8) @Max(64)
    private int passwordMinLength = 10;
    @Min(60) @Max(900)
    private int otpTtlSeconds = 300;

    public int getId() { return id; }
    public int getLocationIntervalSeconds() { return locationIntervalSeconds; }
    public void setLocationIntervalSeconds(int v) { locationIntervalSeconds = v; }
    public int getMaxDevicesPerUser() { return maxDevicesPerUser; }
    public void setMaxDevicesPerUser(int v) { maxDevicesPerUser = v; }
    public int getExternalLicenseDays() { return externalLicenseDays; }
    public void setExternalLicenseDays(int v) { externalLicenseDays = v; }
    public int getMaxFailedLogins() { return maxFailedLogins; }
    public void setMaxFailedLogins(int v) { maxFailedLogins = v; }
    public int getLockoutMinutes() { return lockoutMinutes; }
    public void setLockoutMinutes(int v) { lockoutMinutes = v; }
    public int getSessionTimeoutMinutes() { return sessionTimeoutMinutes; }
    public void setSessionTimeoutMinutes(int v) { sessionTimeoutMinutes = v; }
    public int getPasswordMinLength() { return passwordMinLength; }
    public void setPasswordMinLength(int v) { passwordMinLength = v; }
    public int getOtpTtlSeconds() { return otpTtlSeconds; }
    public void setOtpTtlSeconds(int v) { otpTtlSeconds = v; }

    /** A person is shown online if a position arrived within three intervals (at least 2 minutes). */
    public int onlineThresholdSeconds() {
        return Math.max(120, locationIntervalSeconds * 3);
    }
}
