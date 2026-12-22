package dev.atok.server.tracking;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Storage for live positions and short history. PoC: in memory. Production: Valkey (latest) and PostGIS
 * partitioned tables (history), Tile38 for geofencing at scale.
 */
public interface LocationStore {

    /** Stores the record if it is newer than the current one; returns the previous latest record. */
    Optional<PositionRecord> put(PositionRecord record);

    Optional<PositionRecord> latest(String personnelId);

    Collection<PositionRecord> allLatest();

    List<PositionRecord> history(String personnelId, Instant from, Instant to);

    int size();
}
