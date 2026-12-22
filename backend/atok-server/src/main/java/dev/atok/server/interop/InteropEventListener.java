package dev.atok.server.interop;

import dev.atok.server.drawing.DrawingRepository;
import dev.atok.server.media.MediaRepository;
import dev.atok.server.shared.events.DomainEvents;
import dev.atok.server.symbol.SymbolRepositories.SymbolPlacementRepository;
import dev.atok.server.task.TaskRepository;
import dev.atok.server.tracking.GeofenceRepositories.GeofenceAlertRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Turns domain events into AYDES products. Runs in the publisher's transaction, so the outbox row commits or
 * rolls back together with the change (transactional outbox).
 */
@Component
public class InteropEventListener {

    private final OutboundService outbound;
    private final ProductFactory factory;
    private final SymbolPlacementRepository symbols;
    private final DrawingRepository drawings;
    private final TaskRepository tasks;
    private final GeofenceAlertRepository alerts;
    private final MediaRepository media;

    public InteropEventListener(OutboundService outbound, ProductFactory factory, SymbolPlacementRepository symbols,
                                DrawingRepository drawings, TaskRepository tasks, GeofenceAlertRepository alerts,
                                MediaRepository media) {
        this.outbound = outbound;
        this.factory = factory;
        this.symbols = symbols;
        this.drawings = drawings;
        this.tasks = tasks;
        this.alerts = alerts;
        this.media = media;
    }

    @EventListener
    void on(DomainEvents.SymbolChanged e) {
        symbols.findById(e.placementId()).ifPresent(p -> outbound.prepare(factory.symbol(p, e.lifecycle())));
    }

    @EventListener
    void on(DomainEvents.DrawingChanged e) {
        drawings.findById(e.drawingId()).ifPresent(d -> outbound.prepare(factory.drawing(d, e.lifecycle())));
    }

    @EventListener
    void on(DomainEvents.TaskChanged e) {
        if (e.origin() == DomainEvents.Origin.AYDES) {
            return;
        }
        tasks.findById(e.taskId()).ifPresent(t -> outbound.prepare(factory.task(t, e.lifecycle())));
    }

    @EventListener
    void on(DomainEvents.GeofenceAlertRaised e) {
        alerts.findById(e.alertId()).ifPresent(a -> outbound.prepare(factory.geofenceAlert(a)));
    }

    @EventListener
    void on(DomainEvents.MediaUploaded e) {
        media.findById(e.mediaId()).ifPresent(m -> outbound.prepare(factory.media(m)));
    }

    @EventListener
    void on(DomainEvents.AnalysisPublished e) {
        outbound.prepare(factory.analysis(e.analysisId(), e.payload(), e.incidentId()));
    }
}
