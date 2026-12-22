package dev.atok.server.identity;

import dev.atok.contracts.inbound.AuthenticateResponse;
import dev.atok.contracts.inbound.AydesPersonnel;
import dev.atok.server.identity.OtpChallengeStore.Challenge;
import dev.atok.server.interop.AydesGateway;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.AtokProperties;
import dev.atok.server.shared.Ids;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Login = AYDES authorization (no AYDES record, no access) + directory password + one-time code + device check.
 */
@Service
public class AuthService {

    private final AydesGateway aydes;
    private final UserAccountRepository users;
    private final DeviceRepository devices;
    private final SettingsService settings;
    private final OtpChallengeStore challenges;
    private final TokenService tokens;
    private final AtokProperties props;
    private final Clock clock;

    public AuthService(AydesGateway aydes, UserAccountRepository users, DeviceRepository devices, SettingsService settings,
                       OtpChallengeStore challenges, TokenService tokens, AtokProperties props, Clock clock) {
        this.aydes = aydes;
        this.users = users;
        this.devices = devices;
        this.settings = settings;
        this.challenges = challenges;
        this.tokens = tokens;
        this.props = props;
        this.clock = clock;
    }

    public record LoginRequest(String username, String password, String deviceId, String platform, String deviceModel) {
    }

    public record LoginChallenge(String challengeId, String maskedPhone, Instant expiresAt, String devOtp) {
    }

    public record LoginResult(String accessToken, Instant expiresAt, UserView user) {
    }

    public record UserView(String id, String username, String displayName, String callSign, String category,
                           String institutionId, String teamId, List<String> roles, Instant licenseExpiresAt) {

        static UserView of(UserAccount u) {
            return new UserView(u.getId(), u.getUsername(), u.getDisplayName(), u.getCallSign(), u.getCategory(),
                    u.getInstitutionId(), u.getTeamId(), u.getRoles(), u.getLicenseExpiresAt());
        }
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginChallenge login(LoginRequest req) {
        if (req.username() == null || req.password() == null) {
            throw ApiException.badRequest("CREDENTIALS_REQUIRED", "Username and password are required");
        }
        Instant now = clock.instant();
        SystemSettings s = settings.get();
        UserAccount local = users.findByUsername(req.username()).orElse(null);
        if (local != null && local.getLockedUntil() != null && local.getLockedUntil().isAfter(now)) {
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "Account locked until " + local.getLockedUntil());
        }
        AuthenticateResponse auth = aydes.authenticate(req.username(), req.password());
        if (!auth.valid()) {
            switch (auth.reason() == null ? "" : auth.reason()) {
                case "NOT_REGISTERED" -> throw ApiException.forbidden("USER_NOT_IN_AYDES", "User has no AYDES record");
                case "INACTIVE" -> throw ApiException.forbidden("USER_INACTIVE", "User is inactive in AYDES");
                default -> {
                    if (local != null) {
                        local.setFailedLogins(local.getFailedLogins() + 1);
                        if (local.getFailedLogins() >= s.getMaxFailedLogins()) {
                            local.setLockedUntil(now.plus(s.getLockoutMinutes(), ChronoUnit.MINUTES));
                            local.setFailedLogins(0);
                        }
                    }
                    throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Wrong username or password");
                }
            }
        }
        UserAccount user = mirror(auth.personnel(), local, now, s);
        if (user.getStatus() == UserAccount.Status.LICENSE_EXPIRED) {
            throw ApiException.forbidden("LICENSE_EXPIRED", "License expired");
        }
        if (user.getStatus() == UserAccount.Status.DISABLED) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "Account disabled by AYM");
        }
        Challenge c = challenges.create(user.getId(), req.deviceId(), platformOf(req), req.deviceModel(),
                now.plusSeconds(s.getOtpTtlSeconds()));
        aydes.sendSms(user.getPhone(), "ATOK code: " + c.code());
        return new LoginChallenge(c.id(), mask(user.getPhone()), c.expiresAt(),
                props.auth().exposeDevOtp() ? c.code() : null);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResult verifyOtp(String challengeId, String code) {
        Instant now = clock.instant();
        Challenge c = challenges.get(challengeId)
                .filter(x -> x.expiresAt().isAfter(now))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "OTP_EXPIRED", "Code expired, login again"));
        if (++c.attempts()[0] > OtpChallengeStore.MAX_ATTEMPTS) {
            challenges.remove(challengeId);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OTP_EXPIRED", "Too many attempts, login again");
        }
        if (!c.code().equals(code)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OTP_INVALID", "Wrong code");
        }
        challenges.remove(challengeId);
        UserAccount user = users.findById(c.userId()).orElseThrow(() -> ApiException.notFound("User"));
        if (!"WEB".equals(c.platform())) {
            checkDevice(user, c, now);
        }
        user.setFailedLogins(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        TokenService.IssuedToken t = tokens.issue(user, c.deviceId(), settings.get().getSessionTimeoutMinutes());
        return new LoginResult(t.accessToken(), t.expiresAt(), UserView.of(user));
    }

    public UserView me(String userId) {
        return users.findById(userId).map(UserView::of).orElseThrow(() -> ApiException.notFound("User"));
    }

    /** Device pairing: first devices up to the limit are paired automatically, more need AYM approval. */
    private void checkDevice(UserAccount user, Challenge c, Instant now) {
        if (c.deviceId() == null || c.deviceId().isBlank()) {
            throw ApiException.badRequest("DEVICE_ID_REQUIRED", "Mobile logins must send a device id");
        }
        var existing = devices.findByUserIdAndDeviceId(user.getId(), c.deviceId());
        if (existing.isPresent()) {
            Device d = existing.get();
            if (d.getStatus() == Device.Status.APPROVED) {
                d.setLastSeenAt(now);
                return;
            }
            throw ApiException.forbidden(d.getStatus() == Device.Status.PENDING ? "DEVICE_PENDING_APPROVAL" : "DEVICE_REVOKED",
                    "Device is not approved");
        }
        long approved = devices.findByUserIdOrderByCreatedAtAsc(user.getId()).stream()
                .filter(d -> d.getStatus() == Device.Status.APPROVED).count();
        boolean auto = approved < settings.get().getMaxDevicesPerUser();
        devices.save(new Device(Ids.newId("dev"), user.getId(), c.deviceId(), c.platform(), c.model(),
                auto ? Device.Status.APPROVED : Device.Status.PENDING, now));
        if (!auto) {
            throw ApiException.forbidden("DEVICE_PENDING_APPROVAL", "New device waits for AYM approval");
        }
    }

    private UserAccount mirror(AydesPersonnel p, UserAccount local, Instant now, SystemSettings s) {
        UserAccount u = local != null ? local : new UserAccount(p.personnelId(), p.username());
        u.setDisplayName(p.fullName());
        u.setCallSign(p.callSign());
        u.setCategory(p.category().name());
        u.setInstitutionId(p.institutionId());
        u.setTeamId(p.teamId());
        u.setPhone(p.phone());
        u.setRoles(p.roles());
        u.setSourceVersion(p.meta() == null ? 1 : p.meta().sourceVersion());
        u.setSyncedAt(now);
        if (local == null && u.isExternal()) {
            u.setLicenseExpiresAt(now.plus(s.getExternalLicenseDays(), ChronoUnit.DAYS));
        }
        return users.save(u);
    }

    private static String platformOf(LoginRequest req) {
        return req.platform() == null ? "WEB" : req.platform().toUpperCase(java.util.Locale.ROOT);
    }

    static String mask(String phone) {
        if (phone == null || phone.length() < 4) {
            return "***";
        }
        return "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 4);
    }
}
