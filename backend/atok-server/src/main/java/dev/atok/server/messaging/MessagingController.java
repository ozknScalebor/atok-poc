package dev.atok.server.messaging;

import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
public class MessagingController {

    private final MessagingService messaging;
    private final CallService calls;

    public MessagingController(MessagingService messaging, CallService calls) {
        this.messaging = messaging;
        this.calls = calls;
    }

    @GetMapping("/api/conversations")
    public List<Map<String, Object>> conversations(CurrentUser user) {
        return messaging.list(user);
    }

    public record DirectRequest(String userId) {
    }

    @PostMapping("/api/conversations/direct")
    public Map<String, Object> direct(CurrentUser user, @RequestBody DirectRequest request) {
        return messaging.direct(user, request.userId());
    }

    public record GroupRequest(String title, List<String> memberIds) {
    }

    @PostMapping("/api/conversations/group")
    public Map<String, Object> group(CurrentUser user, @RequestBody GroupRequest request) {
        return messaging.group(user, request.title(), request.memberIds());
    }

    @GetMapping("/api/conversations/{id}/messages")
    public List<Map<String, Object>> messages(CurrentUser user, @PathVariable String id,
                                              @RequestParam(required = false) Instant after,
                                              @RequestParam(defaultValue = "100") int limit) {
        return messaging.messages(user, id, after, limit);
    }

    @PostMapping("/api/conversations/{id}/messages")
    public Map<String, Object> send(CurrentUser user, @PathVariable String id,
                                    @RequestBody MessagingService.SendRequest request) {
        return messaging.send(user, id, request);
    }

    public record ReceiptRequest(List<String> messageIds, String status) {
    }

    @PostMapping("/api/messages/receipts")
    public void receipts(CurrentUser user, @RequestBody ReceiptRequest request) {
        if (request.messageIds() == null || request.messageIds().size() > 500) {
            throw ApiException.badRequest("RECEIPTS_INVALID", "Send 1-500 message ids");
        }
        messaging.receipts(user, request.messageIds(), request.status());
    }

    @GetMapping("/api/admin/conversations/pending")
    public List<Map<String, Object>> pending() {
        return messaging.pendingApprovals();
    }

    @PostMapping("/api/admin/conversations/{id}/{decision}")
    public Map<String, Object> decide(@PathVariable String id, @PathVariable String decision) {
        return messaging.decide(id, "approve".equals(decision));
    }

    public record CallRequest(String calleeId, boolean video) {
    }

    @PostMapping("/api/calls")
    public Map<String, Object> call(CurrentUser user, @RequestBody CallRequest request) {
        return calls.invite(user, request.calleeId(), request.video());
    }

    @PostMapping("/api/calls/{id}/{action}")
    public Map<String, Object> callAction(CurrentUser user, @PathVariable String id, @PathVariable String action) {
        return calls.update(user, id, action);
    }
}
