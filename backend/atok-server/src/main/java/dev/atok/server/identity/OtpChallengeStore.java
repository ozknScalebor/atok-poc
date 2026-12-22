package dev.atok.server.identity;

import dev.atok.server.shared.Ids;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** Pending second-factor challenges. In-memory for the PoC; Valkey when running more than one replica. */
@Component
public class OtpChallengeStore {

    public static final int MAX_ATTEMPTS = 5;

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

    public Challenge create(String userId, String deviceId, String platform, String model, Instant expiresAt) {
        String code = "%06d".formatted(random.nextInt(1_000_000));
        Challenge c = new Challenge(Ids.newId("otp"), userId, code, deviceId, platform, model, expiresAt, new int[] {0});
        challenges.put(c.id(), c);
        return c;
    }

    public Optional<Challenge> get(String id) {
        return Optional.ofNullable(challenges.get(id));
    }

    public void remove(String id) {
        challenges.remove(id);
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.MINUTES)
    void purge() {
        Instant now = Instant.now();
        challenges.values().removeIf(c -> c.expiresAt().isBefore(now));
    }

    public record Challenge(String id, String userId, String code, String deviceId, String platform, String model,
                            Instant expiresAt, int[] attempts) {
    }
}
