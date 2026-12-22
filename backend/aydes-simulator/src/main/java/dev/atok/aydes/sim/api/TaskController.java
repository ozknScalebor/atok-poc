package dev.atok.aydes.sim.api;

import dev.atok.aydes.sim.SimProperties;
import dev.atok.aydes.sim.data.SimDataStore;
import dev.atok.contracts.inbound.AydesTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Simulated AYDES task service. Tasks of AYDES-mastered types are read by ATOK incrementally. */
@RestController
@RequestMapping("/task/v1")
public class TaskController {

    private static final Logger log = LoggerFactory.getLogger(TaskController.class);

    private final SimDataStore store;
    private final SimProperties props;

    public TaskController(SimDataStore store, SimProperties props) {
        this.store = store;
        this.props = props;
    }

    @GetMapping("/tasks")
    public List<AydesTask> tasks(@RequestParam(required = false) Instant updatedSince) {
        return store.tasksUpdatedSince(updatedSince);
    }

    @Scheduled(fixedDelay = 60, initialDelay = 60, timeUnit = TimeUnit.SECONDS)
    void churn() {
        if (props.taskChurnSeconds() > 0) {
            AydesTask t = store.churnTask(Instant.now());
            log.debug("AYDES task {} moved to {}", t.taskId(), t.status());
        }
    }
}
