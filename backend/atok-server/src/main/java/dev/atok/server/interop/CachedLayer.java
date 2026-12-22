package dev.atok.server.interop;

import java.time.Instant;
import java.util.Map;

/** Approved cache copy of an AYDES layer with its sync metadata (EK-1 C.2). */
public record CachedLayer(String layerId, Map<String, Object> data, Instant syncedAt, boolean stale) {
}
