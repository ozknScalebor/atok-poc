package dev.atok.aydes.sim.api;

import dev.atok.aydes.sim.data.SimDataStore;
import dev.atok.contracts.inbound.AuthenticateRequest;
import dev.atok.contracts.inbound.AuthenticateResponse;
import dev.atok.contracts.inbound.AydesPersonnel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Simulated AYDES identity service: personnel registry, roles and directory bind (LDAP/AD or SSO). */
@RestController
@RequestMapping("/identity/v1")
public class IdentityController {

    private final SimDataStore store;

    public IdentityController(SimDataStore store) {
        this.store = store;
    }

    @GetMapping("/users/{username}")
    public ResponseEntity<AydesPersonnel> byUsername(@PathVariable String username) {
        return ResponseEntity.of(store.personnelByUsername(username));
    }

    @GetMapping("/personnel/{personnelId}")
    public ResponseEntity<AydesPersonnel> byId(@PathVariable String personnelId) {
        return ResponseEntity.of(store.personnelById(personnelId));
    }

    @GetMapping("/users")
    public Map<String, Object> page(@RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "500") int size) {
        List<AydesPersonnel> items = store.personnelPage(page, Math.min(size, 2000));
        return Map.of("page", page, "size", size, "total", store.personnelTotal(), "items", items);
    }

    @PostMapping("/authenticate")
    public AuthenticateResponse authenticate(@RequestBody AuthenticateRequest request) {
        return store.personnelByUsername(request.username())
                .map(p -> {
                    if (!p.active()) {
                        return new AuthenticateResponse(false, "INACTIVE", null);
                    }
                    if (!store.defaultPassword().equals(request.password())) {
                        return new AuthenticateResponse(false, "BAD_CREDENTIALS", null);
                    }
                    return new AuthenticateResponse(true, null, p);
                })
                .orElseGet(() -> new AuthenticateResponse(false, "NOT_REGISTERED", null));
    }
}
