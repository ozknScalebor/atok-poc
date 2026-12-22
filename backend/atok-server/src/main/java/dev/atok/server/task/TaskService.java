package dev.atok.server.task;

import dev.atok.contracts.inbound.AydesTask;
import dev.atok.contracts.outbound.LifecycleStatus;
import dev.atok.server.identity.UserAccountRepository;
import dev.atok.server.interop.AydesGateway;
import dev.atok.server.interop.AydesUnavailableException;
import dev.atok.server.interop.ReferenceDataService;
import dev.atok.server.notify.NotificationService;
import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.AtokProperties;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.shared.Ids;
import dev.atok.server.shared.events.DomainEvents.Origin;
import dev.atok.server.shared.events.DomainEvents.TaskChanged;
import dev.atok.server.shared.realtime.RealtimeHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Tasks with one master system per task type (EK-1 C.5). ATOK-mastered tasks are created and edited here;
 * AYDES-mastered tasks are read from AYDES and only their status can change in ATOK (sent back to AYDES).
 */
@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository tasks;
    private final UserAccountRepository users;
    private final AydesGateway aydes;
    private final ReferenceDataService reference;
    private final NotificationService notifications;
    private final RealtimeHub hub;
    private final ApplicationEventPublisher events;
    private final AtokProperties props;
    private final Clock clock;
    private volatile Instant lastSync;

    public TaskService(TaskRepository tasks, UserAccountRepository users, AydesGateway aydes, ReferenceDataService reference,
                       NotificationService notifications, RealtimeHub hub, ApplicationEventPublisher events,
                       AtokProperties props, Clock clock) {
        this.tasks = tasks;
        this.users = users;
        this.aydes = aydes;
        this.reference = reference;
        this.notifications = notifications;
        this.hub = hub;
        this.events = events;
        this.props = props;
        this.clock = clock;
    }

    public record TaskRequest(String taskType, String title, String description, String incidentId,
                              String assigneePersonnelId, String assigneeTeamId, Double lat, Double lon) {
    }

    public String masterOf(String taskType) {
        return props.tasks().masterSystems().getOrDefault(taskType, "ATOK");
    }

    public Map<String, String> taskTypes() {
        return props.tasks().masterSystems();
    }

    @Transactional
    public Map<String, Object> create(CurrentUser user, TaskRequest req) {
        if (!user.isOperator()) {
            throw ApiException.forbidden("OPERATOR_ONLY", "Only AYM operators create tasks");
        }
        if (req.taskType() == null || req.title() == null || req.title().isBlank()) {
            throw ApiException.badRequest("TASK_INVALID", "taskType and title are required");
        }
        if (!"ATOK".equals(masterOf(req.taskType()))) {
            throw ApiException.conflict("TASK_TYPE_MASTERED_BY_AYDES", req.taskType() + " tasks are created in AYDES");
        }
        Instant now = clock.instant();
        String id = Ids.newId("task");
        TaskItem t = new TaskItem(id, req.incidentId() == null ? reference.defaultIncidentId() : req.incidentId(),
                req.taskType(), req.title(), req.description(), "ATOK", "ATOK", id, user.id(), now);
        t.setLat(req.lat());
        t.setLon(req.lon());
        assign(t, req.assigneePersonnelId(), req.assigneeTeamId());
        tasks.save(t);
        changed(t, LifecycleStatus.CREATED, Origin.ATOK);
        return view(t);
    }

    @Transactional
    public Map<String, Object> updateStatus(CurrentUser user, String taskId, String status) {
        if (!TaskItem.STATUSES.contains(status)) {
            throw ApiException.badRequest("STATUS_INVALID", "Unknown status " + status);
        }
        TaskItem t = tasks.findById(taskId).orElseThrow(() -> ApiException.notFound("Task"));
        boolean assignee = user.id().equals(t.getAssigneePersonnelId())
                || (user.teamId() != null && user.teamId().equals(t.getAssigneeTeamId()));
        if (!user.isOperator() && !assignee) {
            throw ApiException.forbidden("NOT_ASSIGNED", "Task is not assigned to you");
        }
        t.setStatus(status);
        t.touch(clock.instant());
        changed(t, status.equals("CANCELLED") ? LifecycleStatus.ARCHIVED : LifecycleStatus.UPDATED, Origin.ATOK);
        return view(t);
    }

    @Transactional
    public Map<String, Object> reassign(CurrentUser user, String taskId, String personnelId, String teamId) {
        if (!user.isOperator()) {
            throw ApiException.forbidden("OPERATOR_ONLY", "Only AYM operators assign tasks");
        }
        TaskItem t = tasks.findById(taskId).orElseThrow(() -> ApiException.notFound("Task"));
        if (!"ATOK".equals(t.getMasterSystem())) {
            throw ApiException.conflict("TASK_MASTERED_BY_AYDES", "Assignment of this task is managed in AYDES");
        }
        assign(t, personnelId, teamId);
        t.touch(clock.instant());
        changed(t, LifecycleStatus.UPDATED, Origin.ATOK);
        return view(t);
    }

    public List<Map<String, Object>> list(CurrentUser user, boolean mine) {
        List<TaskItem> list = mine || !user.isOperator()
                ? tasks.findMine(user.id(), user.teamId() == null ? "-" : user.teamId())
                : tasks.findAllByOrderByUpdatedAtDesc();
        return list.stream().map(TaskService::view).toList();
    }

    /** Pulls AYDES-mastered tasks changed since the last sync. Synced changes are not echoed back to AYDES. */
    @Scheduled(fixedDelayString = "${atok.aydes.sync-interval-seconds:60}", initialDelay = 5, timeUnit = TimeUnit.SECONDS)
    public void scheduledSync() {
        try {
            sync();
        } catch (AydesUnavailableException e) {
            log.warn("AYDES task sync skipped: {}", e.getMessage());
        }
    }

    @Transactional
    public int sync() {
        Instant started = clock.instant();
        int changed = 0;
        for (AydesTask a : aydes.tasks(lastSync)) {
            var existing = tasks.findBySourceSystemAndSourceId("AYDES", a.taskId());
            if (existing.isPresent() && existing.get().getVersion() >= a.meta().sourceVersion()) {
                continue;
            }
            TaskItem t = existing.orElseGet(() -> new TaskItem(Ids.newId("task"), a.commonIncidentId(), a.taskType(),
                    a.title(), a.description(), masterOf(a.taskType()), "AYDES", a.taskId(), "AYDES", started));
            t.setTitle(a.title());
            t.setDescription(a.description());
            t.setStatus(a.status());
            t.setAssigneeTeamId(a.assigneeTeamId());
            if (a.location() != null) {
                t.setLon(a.location().lon());
                t.setLat(a.location().lat());
            }
            t.setVersion(a.meta().sourceVersion());
            t.setUpdatedAt(a.meta().updatedAt());
            tasks.save(t);
            changed(t, existing.isPresent() ? LifecycleStatus.UPDATED : LifecycleStatus.CREATED, Origin.AYDES);
            changed++;
        }
        lastSync = started;
        return changed;
    }

    public Map<String, Long> countByStatus() {
        Map<String, Long> map = new LinkedHashMap<>();
        tasks.countByStatus().forEach(r -> map.put((String) r[0], (Long) r[1]));
        return map;
    }

    private void assign(TaskItem t, String personnelId, String teamId) {
        t.setAssigneePersonnelId(personnelId);
        t.setAssigneeTeamId(teamId);
        if (personnelId != null || teamId != null) {
            if ("NEW".equals(t.getStatus())) {
                t.setStatus("ASSIGNED");
            }
        }
    }

    private void changed(TaskItem t, LifecycleStatus lifecycle, Origin origin) {
        Map<String, Object> view = view(t);
        hub.toOps("task", view);
        if (t.getAssigneePersonnelId() != null) {
            hub.toUser(t.getAssigneePersonnelId(), "task", view);
            if (lifecycle == LifecycleStatus.CREATED) {
                notifications.notify(t.getAssigneePersonnelId(), "TASK_ASSIGNED", t.getId(), t.getTitle());
            }
        }
        if (t.getAssigneeTeamId() != null && lifecycle == LifecycleStatus.CREATED && origin == Origin.ATOK) {
            users.findByTeamId(t.getAssigneeTeamId()).forEach(u -> hub.toUser(u.getId(), "task", view));
        }
        events.publishEvent(new TaskChanged(t.getId(), lifecycle, origin));
    }

    public static Map<String, Object> view(TaskItem t) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", t.getId());
        v.put("incidentId", t.getIncidentId());
        v.put("taskType", t.getTaskType());
        v.put("title", t.getTitle());
        v.put("description", t.getDescription());
        v.put("status", t.getStatus());
        v.put("assigneePersonnelId", t.getAssigneePersonnelId());
        v.put("assigneeTeamId", t.getAssigneeTeamId());
        v.put("lat", t.getLat());
        v.put("lon", t.getLon());
        v.put("masterSystem", t.getMasterSystem());
        v.put("sourceSystem", t.getSourceSystem());
        v.put("sourceId", t.getSourceId());
        v.put("version", t.getVersion());
        v.put("updatedAt", t.getUpdatedAt().toString());
        return v;
    }
}
