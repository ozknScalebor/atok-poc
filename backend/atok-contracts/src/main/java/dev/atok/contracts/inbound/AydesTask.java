package dev.atok.contracts.inbound;

import dev.atok.contracts.GeoJsonPoint;

/** Task record mastered by AYDES. */
public record AydesTask(
        String taskId,
        String commonIncidentId,
        String taskType,
        String title,
        String description,
        String status,
        String assigneeTeamId,
        GeoJsonPoint location,
        SourceMeta meta) {
}
