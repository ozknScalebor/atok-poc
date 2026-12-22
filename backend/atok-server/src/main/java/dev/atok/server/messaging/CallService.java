package dev.atok.server.messaging;

import dev.atok.server.notify.PushGateway;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.AtokProperties;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.realtime.RealtimeHub;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Call signaling only. Media flows through the WebRTC SFU / TURN servers; the PoC returns a placeholder room
 * and token where the SFU (e.g. LiveKit or Jitsi, decided in design) would issue a real one.
 */
@Service
public class CallService {

    private final RealtimeHub hub;
    private final PushGateway push;
    private final AtokProperties props;
    private final Clock clock;
    private final Map<String, Map<String, Object>> calls = new ConcurrentHashMap<>();

    public CallService(RealtimeHub hub, PushGateway push, AtokProperties props, Clock clock) {
        this.hub = hub;
        this.push = push;
        this.props = props;
        this.clock = clock;
    }

    public Map<String, Object> invite(CurrentUser caller, String calleeId, boolean video) {
        String id = Ids.newId("call");
        Map<String, Object> call = new LinkedHashMap<>();
        call.put("callId", id);
        call.put("roomId", "room-" + id);
        call.put("callerId", caller.id());
        call.put("callerName", caller.name());
        call.put("calleeId", calleeId);
        call.put("video", video);
        call.put("status", "RINGING");
        call.put("sfuUrl", props.media().sfuUrl());
        call.put("createdAt", clock.instant().toString());
        calls.put(id, call);
        hub.toUser(calleeId, "call", call);
        push.send(calleeId, Map.of("type", "CALL", "id", id));
        return withToken(call, caller.id());
    }

    public Map<String, Object> update(CurrentUser user, String callId, String action) {
        Map<String, Object> call = calls.get(callId);
        if (call == null) {
            throw ApiException.notFound("Call");
        }
        if (!user.id().equals(call.get("callerId")) && !user.id().equals(call.get("calleeId"))) {
            throw ApiException.forbidden("NOT_A_PARTICIPANT", "Not your call");
        }
        String status = switch (action) {
            case "answer" -> "ACTIVE";
            case "decline" -> "DECLINED";
            case "end" -> "ENDED";
            default -> throw ApiException.badRequest("UNKNOWN_ACTION", "Use answer, decline or end");
        };
        call.put("status", status);
        hub.toUser((String) call.get("callerId"), "call", call);
        hub.toUser((String) call.get("calleeId"), "call", call);
        if (!"ACTIVE".equals(status)) {
            calls.remove(callId);
        }
        return withToken(call, user.id());
    }

    private static Map<String, Object> withToken(Map<String, Object> call, String userId) {
        Map<String, Object> v = new LinkedHashMap<>(call);
        v.put("token", "simulated-sfu-token-for-" + userId);
        return v;
    }
}
