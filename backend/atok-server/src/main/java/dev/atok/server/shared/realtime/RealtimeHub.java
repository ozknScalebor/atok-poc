package dev.atok.server.shared.realtime;

import dev.atok.server.shared.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Server-sent events hub. Each user may hold several streams (web tabs, devices). AYM operators also get
 * the operations feed (positions, alerts, drawings, symbols). Production: Centrifugo or a broker relay so
 * that streams survive across server replicas.
 */
@Component
public class RealtimeHub {

    private static final Logger log = LoggerFactory.getLogger(RealtimeHub.class);
    private static final long STREAM_TIMEOUT_MS = TimeUnit.MINUTES.toMillis(30);

    private final Map<String, Set<SseEmitter>> byUser = new ConcurrentHashMap<>();
    private final Set<SseEmitter> ops = ConcurrentHashMap.newKeySet();

    public SseEmitter connect(CurrentUser user) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        byUser.computeIfAbsent(user.id(), k -> ConcurrentHashMap.newKeySet()).add(emitter);
        if (user.isOperator()) {
            ops.add(emitter);
        }
        Runnable remove = () -> remove(user.id(), emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        send(emitter, "hello", Map.of("userId", user.id(), "operator", user.isOperator()), user.id());
        return emitter;
    }

    public void toUser(String userId, String event, Object data) {
        Set<SseEmitter> set = byUser.get(userId);
        if (set != null) {
            set.forEach(e -> send(e, event, data, userId));
        }
    }

    public void toUsers(Collection<String> userIds, String event, Object data) {
        userIds.forEach(id -> toUser(id, event, data));
    }

    public void toOps(String event, Object data) {
        ops.forEach(e -> send(e, event, data, null));
    }

    public boolean isConnected(String userId) {
        Set<SseEmitter> set = byUser.get(userId);
        return set != null && !set.isEmpty();
    }

    public int connections() {
        return byUser.values().stream().mapToInt(Set::size).sum();
    }

    @Scheduled(fixedRate = 25, timeUnit = TimeUnit.SECONDS)
    void heartbeat() {
        byUser.forEach((userId, set) -> set.forEach(e -> {
            try {
                e.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException ex) {
                remove(userId, e);
            }
        }));
    }

    private void send(SseEmitter emitter, String event, Object data, String userId) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException ex) {
            log.debug("Dropping stream: {}", ex.getMessage());
            if (userId != null) {
                remove(userId, emitter);
            } else {
                ops.remove(emitter);
            }
        }
    }

    private void remove(String userId, SseEmitter emitter) {
        ops.remove(emitter);
        Set<SseEmitter> set = byUser.get(userId);
        if (set != null) {
            set.remove(emitter);
            if (set.isEmpty()) {
                byUser.remove(userId, set);
            }
        }
    }
}
