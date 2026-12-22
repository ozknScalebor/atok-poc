package dev.atok.aydes.sim.api;

import dev.atok.aydes.sim.data.SimDataStore;
import dev.atok.contracts.inbound.AydesIncident;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Simulated AYDES incident service. */
@RestController
@RequestMapping("/incident/v1")
public class IncidentController {

    private final SimDataStore store;

    public IncidentController(SimDataStore store) {
        this.store = store;
    }

    @GetMapping("/incidents")
    public List<AydesIncident> incidents(@RequestParam(required = false) String status) {
        return store.incidents().stream().filter(i -> status == null || i.status().equals(status)).toList();
    }
}
