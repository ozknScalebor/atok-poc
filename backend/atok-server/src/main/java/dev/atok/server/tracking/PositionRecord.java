package dev.atok.server.tracking;

import java.time.Instant;

/** Last known position of one person, with the profile fields the map card needs. */
public record PositionRecord(
        String personnelId,
        String displayName,
        String callSign,
        String institutionId,
        String teamId,
        double lat,
        double lon,
        Double accuracyM,
        Double speedMps,
        Double headingDeg,
        Integer batteryPct,
        String source,
        Instant recordedAt,
        Instant receivedAt) {
}
