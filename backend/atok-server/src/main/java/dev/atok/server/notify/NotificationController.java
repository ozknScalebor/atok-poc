package dev.atok.server.notify;

import dev.atok.server.shared.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public List<Map<String, Object>> list(CurrentUser user) {
        return service.list(user.id());
    }

    @PostMapping("/{id}/read")
    public void read(CurrentUser user, @PathVariable String id) {
        service.markRead(user.id(), id);
    }
}
