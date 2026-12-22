package dev.atok.server.interop;

import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.AtokProperties.OutboundMode;
import dev.atok.server.shared.CurrentUser;
import dev.atok.server.task.TaskService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** AYM view of the AYDES integration: health, cache state, outbox and delivery mode. */
@RestController
@RequestMapping("/api/interop")
public class InteropController {

    private final AydesGateway aydes;
    private final ReferenceDataService reference;
    private final OutboundService outbound;
    private final OutboundProductRepository outbox;
    private final OperationSummaryService summary;
    private final TaskService tasks;

    public InteropController(AydesGateway aydes, ReferenceDataService reference, OutboundService outbound,
                             OutboundProductRepository outbox, OperationSummaryService summary, TaskService tasks) {
        this.aydes = aydes;
        this.reference = reference;
        this.outbound = outbound;
        this.outbox = outbox;
        this.summary = summary;
        this.tasks = tasks;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("outboundMode", outbound.mode());
        s.put("circuits", aydes.circuitStates());
        s.put("cache", reference.status());
        s.put("outbox", outbound.counts());
        return s;
    }

    @GetMapping("/outbox")
    public Map<String, Object> outbox(@RequestParam(required = false) String type,
                                      @RequestParam(required = false) OutboundProduct.Status status,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "50") int size) {
        Page<OutboundProduct> p = outbox.search(type, status, PageRequest.of(page, Math.min(size, 200)));
        return Map.of("total", p.getTotalElements(), "items", p.getContent().stream().map(o -> {
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("id", o.getId());
            v.put("productType", o.getProductType());
            v.put("productId", o.getProductId());
            v.put("commonIncidentId", o.getCommonIncidentId());
            v.put("version", o.getProductVersion());
            v.put("lifecycleStatus", o.getLifecycleStatus());
            v.put("status", o.getStatus());
            v.put("errors", o.getErrors());
            v.put("attempts", o.getAttempts());
            v.put("createdAt", o.getCreatedAt().toString());
            return v;
        }).toList());
    }

    /** The exact JSON prepared for AYDES. */
    @GetMapping(path = "/outbox/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> payload(@PathVariable String id) {
        return outbox.findById(id).map(o -> ResponseEntity.ok(o.getPayloadJson()))
                .orElseThrow(() -> ApiException.notFound("Outbound product"));
    }

    public record ModeRequest(OutboundMode mode, boolean releaseHeld) {
    }

    @PutMapping("/outbound-mode")
    public Map<String, Object> mode(CurrentUser user, @RequestBody ModeRequest request) {
        if (!user.isAdmin()) {
            throw ApiException.forbidden("ADMIN_ONLY", "Only AYM administrators change the delivery mode");
        }
        return Map.of("outboundMode", outbound.setMode(request.mode(), request.releaseHeld()));
    }

    @PostMapping("/sync")
    public Map<String, Object> sync() {
        reference.syncAll();
        int changedTasks = tasks.sync();
        return Map.of("cache", reference.status(), "tasksChanged", changedTasks);
    }

    @PostMapping("/products/operation-summary")
    public Map<String, Object> operationSummary() {
        OutboundProduct p = summary.publish();
        return Map.of("id", p.getId(), "status", p.getStatus());
    }
}
