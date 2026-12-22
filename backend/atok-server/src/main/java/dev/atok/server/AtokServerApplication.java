package dev.atok.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ATOK server. One deployable that hosts the core, tracking, messaging, media, interop and notify modules.
 * Modules talk through Spring application events and small service interfaces, so each can later be moved
 * to its own deployable (hybrid architecture) without changing callers.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@EnableJpaRepositories(considerNestedRepositories = true)
public class AtokServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AtokServerApplication.class, args);
    }
}
