package dev.atok.contracts.inbound;

import dev.atok.contracts.GeoJsonPoint;

import java.time.Instant;
import java.util.List;

/** Incident record; commonIncidentId is shared by ATOK and AYDES (EK-1 C.5). */
public record AydesIncident(
        String commonIncidentId,
        String title,
        String type,
        String status,
        Instant startedAt,
        GeoJsonPoint center,
        List<String> provinces,
        SourceMeta meta) {
}
