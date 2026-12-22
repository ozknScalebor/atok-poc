package dev.atok.aydes.sim.api;

import dev.atok.contracts.inbound.SmsRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Simulated institutional SMS gateway used for the second authentication factor. Nothing is sent. */
@RestController
@RequestMapping("/sms/v1")
public class SmsController {

    private static final Logger log = LoggerFactory.getLogger(SmsController.class);

    private final Map<String, String> lastByPhone = new ConcurrentHashMap<>();

    @PostMapping("/messages")
    public ResponseEntity<Map<String, Object>> send(@RequestBody SmsRequest request) {
        lastByPhone.put(request.phone(), request.text());
        log.debug("Simulated SMS to {}: {}", request.phone(), request.text());
        return ResponseEntity.accepted().body(Map.of("queued", true));
    }

    @GetMapping("/messages/latest")
    public ResponseEntity<Map<String, String>> latest(@RequestParam String phone) {
        String text = lastByPhone.get(phone);
        return text == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(Map.of("phone", phone, "text", text));
    }
}
