package dev.atok.aydes.sim.chaos;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/** Holds fault-injection settings per simulated service, used to demonstrate ATOK resilience. */
@Component
public class ChaosRegistry {

    private final Map<String, ChaosSettings> settings = new ConcurrentHashMap<>();

    public ChaosSettings get(String service) {
        return settings.getOrDefault(service, ChaosSettings.NONE);
    }

    public void put(String service, ChaosSettings value) {
        if (value == null || value.equals(ChaosSettings.NONE)) {
            settings.remove(service);
        } else {
            settings.put(service, value);
        }
    }

    public void reset() {
        settings.clear();
    }

    public Map<String, ChaosSettings> snapshot() {
        return new TreeMap<>(settings);
    }
}
