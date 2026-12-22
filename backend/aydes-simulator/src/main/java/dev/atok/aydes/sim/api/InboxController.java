package dev.atok.aydes.sim.api;

import dev.atok.contracts.ContractValidator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Simulated AYDES product inbox. Accepts ATOK products only when they match the contract schema, which
 * makes it a consumer-side contract check. Keeps the last 5,000 products in memory for inspection.
 */
@RestController
@RequestMapping("/inbox/v1")
public class InboxController {

    private static final int MAX_KEPT = 5_000;

    private final ContractValidator validator = new ContractValidator();
    private final Deque<Map<String, Object>> received = new ConcurrentLinkedDeque<>();
    private final Map<String, AtomicLong> accepted = new ConcurrentHashMap<>();
    private final AtomicLong rejected = new AtomicLong();

    @PostMapping(value = "/products", consumes = "application/json")
    public ResponseEntity<Map<String, Object>> receive(@RequestBody String body) {
        List<String> errors = validator.validateOutbound(body);
        if (!errors.isEmpty()) {
            rejected.incrementAndGet();
            return ResponseEntity.unprocessableContent().body(Map.of("accepted", false, "errors", errors));
        }
        String type = extract(body, "productType");
        accepted.computeIfAbsent(type, k -> new AtomicLong()).incrementAndGet();
        received.addFirst(Map.of("receivedAt", Instant.now().toString(), "productType", type, "body", body));
        while (received.size() > MAX_KEPT) {
            received.pollLast();
        }
        return ResponseEntity.accepted().body(Map.of("accepted", true));
    }

    @GetMapping("/products")
    public List<Map<String, Object>> list(@RequestParam(defaultValue = "50") int limit) {
        return new ArrayList<>(received).stream().limit(limit).toList();
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Long> byType = new TreeMap<>();
        accepted.forEach((k, v) -> byType.put(k, v.get()));
        return Map.of("accepted", byType, "rejected", rejected.get());
    }

    private static String extract(String json, String field) {
        int i = json.indexOf("\"" + field + "\"");
        if (i < 0) {
            return "UNKNOWN";
        }
        int start = json.indexOf('"', json.indexOf(':', i) + 1) + 1;
        return json.substring(start, json.indexOf('"', start));
    }
}
