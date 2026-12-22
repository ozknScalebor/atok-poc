package dev.atok.contracts.inbound;

import java.time.Instant;

/** Source metadata of an AYDES master record (EK-1 C.2). */
public record SourceMeta(String sourceSystem, String sourceId, long sourceVersion, Instant updatedAt) {

    public static SourceMeta aydes(String sourceId, long version, Instant updatedAt) {
        return new SourceMeta("AYDES", sourceId, version, updatedAt);
    }
}
