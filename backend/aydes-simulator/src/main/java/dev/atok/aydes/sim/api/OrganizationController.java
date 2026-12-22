package dev.atok.aydes.sim.api;

import dev.atok.aydes.sim.data.SimDataStore;
import dev.atok.contracts.inbound.AydesInstitution;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.Map;

/** Simulated AYDES organization service: institutions, teams, groups and NGO verification. */
@RestController
@RequestMapping("/organization/v1")
public class OrganizationController {

    private final SimDataStore store;

    public OrganizationController(SimDataStore store) {
        this.store = store;
    }

    @GetMapping("/institutions")
    public Collection<AydesInstitution> institutions() {
        return store.institutions();
    }

    @GetMapping("/institutions/{id}")
    public ResponseEntity<AydesInstitution> institution(@PathVariable String id) {
        return ResponseEntity.of(store.institution(id));
    }

    @GetMapping("/ngo-verifications/{institutionId}")
    public ResponseEntity<Map<String, Object>> verification(@PathVariable String institutionId) {
        return ResponseEntity.of(store.institution(institutionId)
                .map(i -> Map.of("institutionId", i.institutionId(), "verified", i.verified(), "type", i.type())));
    }
}
