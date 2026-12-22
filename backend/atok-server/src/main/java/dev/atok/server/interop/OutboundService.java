package dev.atok.server.interop;

import dev.atok.contracts.ContractValidator;
import dev.atok.contracts.outbound.DeliveryMode;
import dev.atok.contracts.outbound.ProductEnvelope;
import dev.atok.server.shared.AtokProperties;
import dev.atok.server.shared.AtokProperties.OutboundMode;
import dev.atok.server.shared.Ids;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Prepares AYDES products: serialise, validate against the contract schema, store in the outbox. A dispatcher
 * pushes PREPARED products when the mode is SEND; in DRY_RUN products are held and never leave ATOK.
 */
@Service
public class OutboundService {

    private static final Logger log = LoggerFactory.getLogger(OutboundService.class);
    private static final int MAX_ATTEMPTS = 10;

    private final OutboundProductRepository outbox;
    private final AydesGateway aydes;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final ContractValidator validator = new ContractValidator();
    private final AtomicReference<OutboundMode> mode;

    public OutboundService(OutboundProductRepository outbox, AydesGateway aydes, ObjectMapper mapper, AtokProperties props,
                           Clock clock) {
        this.outbox = outbox;
        this.aydes = aydes;
        this.mapper = mapper;
        this.clock = clock;
        this.mode = new AtomicReference<>(props.aydes().outboundMode() == null ? OutboundMode.DRY_RUN : props.aydes().outboundMode());
    }

    /** Serialises and validates an envelope. Exposed so SERVE endpoints return exactly what is validated here. */
    public String toJson(ProductEnvelope envelope) {
        return mapper.writeValueAsString(envelope);
    }

    public List<String> validate(String json) {
        return validator.validateOutbound(json);
    }

    @Transactional
    public OutboundProduct prepare(ProductEnvelope envelope) {
        if (envelope.deliveryMode() != DeliveryMode.PUSH) {
            throw new IllegalArgumentException(envelope.productType() + " is served, not pushed");
        }
        String json = toJson(envelope);
        List<String> errors = validate(json);
        OutboundProduct.Status status = !errors.isEmpty() ? OutboundProduct.Status.INVALID
                : mode.get() == OutboundMode.SEND ? OutboundProduct.Status.PREPARED : OutboundProduct.Status.HELD_DRY_RUN;
        if (!errors.isEmpty()) {
            log.warn("Product {} {} failed contract validation: {}", envelope.productType(), envelope.productId(), errors);
        }
        return outbox.save(new OutboundProduct(Ids.newId("out"), envelope.productType().name(), envelope.productId(),
                envelope.commonIncidentId(), envelope.version(), envelope.lifecycleStatus().name(), status, json,
                errors.isEmpty() ? null : String.join("; ", errors), clock.instant()));
    }

    @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.SECONDS)
    public void dispatch() {
        if (mode.get() != OutboundMode.SEND) {
            return;
        }
        for (OutboundProduct p : outbox.findByStatusOrderByCreatedAtAsc(OutboundProduct.Status.PREPARED, PageRequest.of(0, 200))) {
            try {
                AydesGateway.PushResult r = aydes.pushProduct(p.getPayloadJson());
                p.incAttempts();
                if (r.accepted()) {
                    p.setStatus(OutboundProduct.Status.SENT);
                    p.setSentAt(clock.instant());
                } else {
                    p.setStatus(OutboundProduct.Status.REJECTED);
                    p.setErrors(String.join("; ", r.errors()));
                }
            } catch (AydesUnavailableException e) {
                p.incAttempts();
                p.setErrors(e.getMessage());
                if (p.getAttempts() >= MAX_ATTEMPTS) {
                    p.setStatus(OutboundProduct.Status.FAILED);
                }
                outbox.save(p);
                log.debug("AYDES inbox unavailable, will retry: {}", e.getMessage());
                return;
            }
            outbox.save(p);
        }
    }

    public OutboundMode mode() {
        return mode.get();
    }

    @Transactional
    public OutboundMode setMode(OutboundMode newMode, boolean releaseHeld) {
        mode.set(newMode);
        if (newMode == OutboundMode.SEND && releaseHeld) {
            outbox.releaseHeld();
        }
        return newMode;
    }

    public Map<String, Map<String, Long>> counts() {
        Map<String, Map<String, Long>> result = new TreeMap<>();
        for (Object[] row : outbox.counts()) {
            result.computeIfAbsent((String) row[0], k -> new TreeMap<>()).put(row[1].toString(), (Long) row[2]);
        }
        return result;
    }
}
