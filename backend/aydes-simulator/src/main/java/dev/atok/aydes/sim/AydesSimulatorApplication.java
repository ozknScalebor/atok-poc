package dev.atok.aydes.sim;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Simulates the AYDES services ATOK depends on. Each logical service lives under its own path prefix
 * (identity, organization, incident, gis, symbology, task, routing, inbox, sms) so it can be exposed by one
 * instance or split across several instances with {@code sim.enabled-services}.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class AydesSimulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AydesSimulatorApplication.class, args);
    }
}
