package dev.atok.server.identity;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cached access to the single settings row. */
@Service
public class SettingsService {

    public interface SettingsRepository extends JpaRepository<SystemSettings, Integer> {
    }

    private final SettingsRepository repo;
    private volatile SystemSettings cached;

    public SettingsService(SettingsRepository repo) {
        this.repo = repo;
    }

    /** Creates the settings row once at start-up so concurrent first requests never race to insert it. */
    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        get();
    }

    public SystemSettings get() {
        SystemSettings s = cached;
        if (s == null) {
            synchronized (this) {
                s = cached;
                if (s == null) {
                    s = repo.findById(1).orElseGet(() -> repo.save(new SystemSettings()));
                    cached = s;
                }
            }
        }
        return s;
    }

    @Transactional
    public SystemSettings update(SystemSettings incoming) {
        SystemSettings s = repo.findById(1).orElseGet(SystemSettings::new);
        s.setLocationIntervalSeconds(incoming.getLocationIntervalSeconds());
        s.setMaxDevicesPerUser(incoming.getMaxDevicesPerUser());
        s.setExternalLicenseDays(incoming.getExternalLicenseDays());
        s.setMaxFailedLogins(incoming.getMaxFailedLogins());
        s.setLockoutMinutes(incoming.getLockoutMinutes());
        s.setSessionTimeoutMinutes(incoming.getSessionTimeoutMinutes());
        s.setPasswordMinLength(incoming.getPasswordMinLength());
        s.setOtpTtlSeconds(incoming.getOtpTtlSeconds());
        cached = repo.save(s);
        return cached;
    }
}
