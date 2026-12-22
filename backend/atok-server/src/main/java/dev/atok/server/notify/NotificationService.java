package dev.atok.server.notify;

import dev.atok.server.shared.Ids;
import dev.atok.server.shared.realtime.RealtimeHub;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationRepository repo;
    private final RealtimeHub hub;
    private final PushGateway push;
    private final Clock clock;

    public NotificationService(NotificationRepository repo, RealtimeHub hub, PushGateway push, Clock clock) {
        this.repo = repo;
        this.hub = hub;
        this.push = push;
        this.clock = clock;
    }

    /** Stores the notification, sends it on open streams and an empty push to devices. */
    @Transactional
    public Notification notify(String userId, String type, String refId, String params) {
        Notification n = repo.save(new Notification(Ids.newId("ntf"), userId, type, refId, params, clock.instant()));
        hub.toUser(userId, "notification", view(n));
        push.send(userId, Map.of("type", type, "id", n.getId()));
        return n;
    }

    public List<Map<String, Object>> list(String userId) {
        return repo.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 100)).stream().map(NotificationService::view).toList();
    }

    @Transactional
    public void markRead(String userId, String id) {
        repo.findById(id).filter(n -> n.getUserId().equals(userId)).ifPresent(n -> n.setReadAt(clock.instant()));
    }

    static Map<String, Object> view(Notification n) {
        return Map.of("id", n.getId(), "type", n.getType(), "refId", n.getRefId() == null ? "" : n.getRefId(),
                "params", n.getParams() == null ? "" : n.getParams(), "createdAt", n.getCreatedAt().toString(),
                "read", n.getReadAt() != null);
    }
}
