package dev.atok.server.shared.events;

import dev.atok.contracts.outbound.LifecycleStatus;

import java.util.Map;

/**
 * Events published between modules. Today they travel in-process (Spring events); when a module is split
 * out they map 1:1 to broker messages (RabbitMQ) without changing publishers.
 */
public final class DomainEvents {

    private DomainEvents() {
    }

    /** Where a change came from: ATOK users or an AYDES sync. Synced changes are not echoed back. */
    public enum Origin { ATOK, AYDES }

    public record SymbolChanged(String placementId, LifecycleStatus lifecycle) {
    }

    public record DrawingChanged(String drawingId, LifecycleStatus lifecycle) {
    }

    public record TaskChanged(String taskId, LifecycleStatus lifecycle, Origin origin) {
    }

    public record GeofenceAlertRaised(String alertId) {
    }

    public record MediaUploaded(String mediaId) {
    }

    public record AnalysisPublished(String analysisId, Map<String, Object> payload, String incidentId) {
    }
}
