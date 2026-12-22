package dev.atok.contracts.outbound;

import java.time.Instant;
import java.util.Map;

/**
 * Common envelope of every ATOK -> AYDES product.
 * Schema: {@code schemas/aydes/v1/outbound/product-envelope.schema.json}.
 */
public record ProductEnvelope(
        String schemaVersion,
        ProductType productType,
        String productId,
        String commonIncidentId,
        long version,
        LifecycleStatus lifecycleStatus,
        AccessClass accessClass,
        DeliveryMode deliveryMode,
        String sourceSystem,
        Instant producedAt,
        String crs,
        Map<String, Object> payload) {

    public static final String SCHEMA_VERSION = "1.0";
    public static final String CRS84 = "OGC:CRS84";
    public static final String NO_INCIDENT = "NONE";

    public static ProductEnvelope of(ProductType type, String productId, String commonIncidentId, long version,
                                     LifecycleStatus status, AccessClass accessClass, Instant producedAt,
                                     Map<String, Object> payload) {
        return new ProductEnvelope(SCHEMA_VERSION, type, productId,
                commonIncidentId == null ? NO_INCIDENT : commonIncidentId, version, status, accessClass,
                type.deliveryMode(), "ATOK", producedAt, CRS84, payload);
    }
}
