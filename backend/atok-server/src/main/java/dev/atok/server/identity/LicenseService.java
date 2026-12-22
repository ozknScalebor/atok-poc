package dev.atok.server.identity;

import dev.atok.server.notify.NotificationService;
import dev.atok.server.shared.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeUnit;

/**
 * External users get a one-month license. Warn 7 days and 1 day before expiry, deactivate when it expires.
 * AYM can extend or end a license early.
 */
@Service
public class LicenseService {

    private static final Logger log = LoggerFactory.getLogger(LicenseService.class);

    private final UserAccountRepository users;
    private final NotificationService notifications;
    private final Clock clock;

    public LicenseService(UserAccountRepository users, NotificationService notifications, Clock clock) {
        this.users = users;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS)
    public void scheduledSweep() {
        sweep(clock.instant());
    }

    /** Returns the number of accounts deactivated. */
    @Transactional
    public int sweep(Instant now) {
        int deactivated = 0;
        for (UserAccount u : users.findLicensesExpiringBefore(now.plus(7, ChronoUnit.DAYS))) {
            Instant exp = u.getLicenseExpiresAt();
            if (!exp.isAfter(now)) {
                u.setStatus(UserAccount.Status.LICENSE_EXPIRED);
                notifications.notify(u.getId(), "LICENSE_EXPIRED", u.getId(), exp.toString());
                deactivated++;
            } else if (!exp.isAfter(now.plus(1, ChronoUnit.DAYS))) {
                if (!u.isWarned1Day()) {
                    u.setWarned1Day(true);
                    u.setWarned7Days(true);
                    notifications.notify(u.getId(), "LICENSE_EXPIRES_1D", u.getId(), exp.toString());
                }
            } else if (!u.isWarned7Days()) {
                u.setWarned7Days(true);
                notifications.notify(u.getId(), "LICENSE_EXPIRES_7D", u.getId(), exp.toString());
            }
        }
        if (deactivated > 0) {
            log.info("Deactivated {} accounts with expired licenses", deactivated);
        }
        return deactivated;
    }

    @Transactional
    public UserAccount extend(String userId, int days) {
        UserAccount u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (!u.isExternal()) {
            throw ApiException.badRequest("NO_LICENSE", "AFAD staff accounts have no license expiry");
        }
        Instant now = clock.instant();
        Instant base = u.getLicenseExpiresAt() != null && u.getLicenseExpiresAt().isAfter(now) ? u.getLicenseExpiresAt() : now;
        u.setLicenseExpiresAt(base.plus(days, ChronoUnit.DAYS));
        u.setWarned1Day(false);
        u.setWarned7Days(false);
        u.setStatus(UserAccount.Status.ACTIVE);
        return u;
    }

    @Transactional
    public UserAccount deactivate(String userId) {
        UserAccount u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        u.setStatus(u.isExternal() ? UserAccount.Status.LICENSE_EXPIRED : UserAccount.Status.DISABLED);
        if (u.isExternal()) {
            u.setLicenseExpiresAt(clock.instant());
        }
        return u;
    }

    @Transactional
    public UserAccount activate(String userId) {
        UserAccount u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (u.isExternal() && (u.getLicenseExpiresAt() == null || !u.getLicenseExpiresAt().isAfter(clock.instant()))) {
            throw ApiException.conflict("LICENSE_EXPIRED", "Extend the license to activate this account");
        }
        u.setStatus(UserAccount.Status.ACTIVE);
        return u;
    }
}
