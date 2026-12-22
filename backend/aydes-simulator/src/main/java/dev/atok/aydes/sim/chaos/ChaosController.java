package dev.atok.aydes.sim.chaos;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Control plane of the simulator (not part of AYDES): fault injection per service. */
@RestController
@RequestMapping("/sim/v1/chaos")
public class ChaosController {

    private final ChaosRegistry registry;

    public ChaosController(ChaosRegistry registry) {
        this.registry = registry;
    }

    @GetMapping
    public Map<String, ChaosSettings> list() {
        return registry.snapshot();
    }

    @PutMapping("/{service}")
    public ChaosSettings set(@PathVariable String service, @RequestBody ChaosSettings settings) {
        registry.put(service, settings);
        return registry.get(service);
    }

    @DeleteMapping
    public Map<String, ChaosSettings> reset() {
        registry.reset();
        return registry.snapshot();
    }
}
