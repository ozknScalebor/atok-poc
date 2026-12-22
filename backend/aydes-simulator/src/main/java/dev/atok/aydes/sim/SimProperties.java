package dev.atok.aydes.sim;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Set;

@ConfigurationProperties("sim")
public record SimProperties(
        int personnelCount,
        int operatorCount,
        long seed,
        String defaultPassword,
        String apiKey,
        Set<String> enabledServices,
        int taskChurnSeconds) {
}
