package dev.atok.server.interop;

import dev.atok.server.drawing.DrawingRepository;
import dev.atok.server.messaging.MessagingRepositories.MessageRepository;
import dev.atok.server.shared.Ids;
import dev.atok.server.symbol.SymbolRepositories.SymbolPlacementRepository;
import dev.atok.server.task.TaskService;
import dev.atok.server.tracking.GeofenceRepositories.GeofenceAlertRepository;
import dev.atok.server.tracking.TrackingService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Hourly operation summary product (EK-1 C.4). */
@Service
public class OperationSummaryService {

    private final TrackingService tracking;
    private final TaskService tasks;
    private final GeofenceAlertRepository alerts;
    private final MessageRepository messages;
    private final DrawingRepository drawings;
    private final SymbolPlacementRepository symbols;
    private final ReferenceDataService reference;
    private final ProductFactory factory;
    private final OutboundService outbound;
    private final Clock clock;
    private volatile Instant periodStart;

    public OperationSummaryService(TrackingService tracking, TaskService tasks, GeofenceAlertRepository alerts,
                                   MessageRepository messages, DrawingRepository drawings, SymbolPlacementRepository symbols,
                                   ReferenceDataService reference, ProductFactory factory, OutboundService outbound,
                                   Clock clock) {
        this.tracking = tracking;
        this.tasks = tasks;
        this.alerts = alerts;
        this.messages = messages;
        this.drawings = drawings;
        this.symbols = symbols;
        this.reference = reference;
        this.factory = factory;
        this.outbound = outbound;
        this.clock = clock;
        this.periodStart = clock.instant();
    }

    @Scheduled(fixedRate = 1, initialDelay = 1, timeUnit = TimeUnit.HOURS)
    public void hourly() {
        publish();
    }

    @Transactional
    public OutboundProduct publish() {
        Instant end = clock.instant();
        Map<String, Object> stats = tracking.stats();
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("periodStart", periodStart.toString());
        p.put("periodEnd", end.toString());
        p.put("knownPersonnel", ((Number) stats.get("known")).longValue());
        p.put("onlinePersonnel", ((Number) stats.get("online")).longValue());
        p.put("tasksByStatus", tasks.countByStatus());
        p.put("geofenceAlerts", alerts.count());
        p.put("messages", messages.count());
        p.put("drawings", drawings.count());
        p.put("symbols", symbols.count());
        periodStart = end;
        return outbound.prepare(factory.operationSummary(Ids.newId("ops"), reference.defaultIncidentId(), p));
    }
}
