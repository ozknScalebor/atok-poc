package dev.atok.server.task;

import dev.atok.server.shared.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class TaskController {

    private final TaskService tasks;

    public TaskController(TaskService tasks) {
        this.tasks = tasks;
    }

    @GetMapping("/api/tasks")
    public List<Map<String, Object>> list(CurrentUser user, @RequestParam(defaultValue = "false") boolean mine) {
        return tasks.list(user, mine);
    }

    @GetMapping("/api/tasks/types")
    public Map<String, String> types() {
        return tasks.taskTypes();
    }

    @PostMapping("/api/tasks")
    public Map<String, Object> create(CurrentUser user, @RequestBody TaskService.TaskRequest request) {
        return tasks.create(user, request);
    }

    public record StatusRequest(String status) {
    }

    @PatchMapping("/api/tasks/{id}/status")
    public Map<String, Object> status(CurrentUser user, @PathVariable String id, @RequestBody StatusRequest request) {
        return tasks.updateStatus(user, id, request.status());
    }

    public record AssignRequest(String personnelId, String teamId) {
    }

    @PatchMapping("/api/tasks/{id}/assignee")
    public Map<String, Object> assign(CurrentUser user, @PathVariable String id, @RequestBody AssignRequest request) {
        return tasks.reassign(user, id, request.personnelId(), request.teamId());
    }
}
