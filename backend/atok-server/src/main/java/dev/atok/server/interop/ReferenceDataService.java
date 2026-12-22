package dev.atok.server.interop;

import dev.atok.contracts.inbound.AydesIncident;
import dev.atok.contracts.inbound.AydesInstitution;
import dev.atok.contracts.inbound.AydesSymbolSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Cache of AYDES master data (institutions, incidents, symbol set, GIS layers). ATOK never owns this data; it
 * keeps the last good copy with its sync time so it keeps working while AYDES is unreachable.
 */
@Service
public class ReferenceDataService {

    private static final Logger log = LoggerFactory.getLogger(ReferenceDataService.class);
    private static final Duration LAYER_TTL = Duration.ofMinutes(5);
    public static final List<String> LAYERS = List.of("assembly-areas", "shelters", "depots", "active-faults", "risk-zones");

    private final AydesGateway aydes;
    private final Clock clock;

    private volatile Map<String, AydesInstitution> institutions = Map.of();
    private volatile Map<String, String> teamNames = Map.of();
    private volatile List<AydesIncident> incidents = List.of();
    private volatile AydesSymbolSet symbolSet;
    private final Map<String, CachedLayer> layers = new ConcurrentHashMap<>();
    private final Map<String, Instant> lastSync = new ConcurrentHashMap<>();
    private final Map<String, String> lastError = new ConcurrentHashMap<>();

    public ReferenceDataService(AydesGateway aydes, Clock clock) {
        this.aydes = aydes;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStart() {
        syncAll();
    }

    @Scheduled(fixedDelayString = "${atok.aydes.sync-interval-seconds:60}", initialDelayString = "${atok.aydes.sync-interval-seconds:60}",
            timeUnit = TimeUnit.SECONDS)
    public void syncAll() {
        sync("institutions", () -> {
            Map<String, AydesInstitution> map = new LinkedHashMap<>();
            Map<String, String> teams = new ConcurrentHashMap<>();
            for (AydesInstitution i : aydes.institutions()) {
                map.put(i.institutionId(), i);
                if (i.teams() != null) {
                    i.teams().forEach(t -> teams.put(t.teamId(), t.name()));
                }
            }
            institutions = map;
            teamNames = teams;
        });
        sync("incidents", () -> incidents = List.copyOf(aydes.incidents()));
        sync("symbols", () -> symbolSet = aydes.symbolSet());
    }

    private void sync(String dataset, Runnable action) {
        try {
            action.run();
            lastSync.put(dataset, clock.instant());
            lastError.remove(dataset);
        } catch (RuntimeException e) {
            lastError.put(dataset, e.getMessage());
            log.warn("AYDES sync of {} failed, keeping cached copy: {}", dataset, e.getMessage());
        }
    }

    public Map<String, AydesInstitution> institutions() {
        if (institutions.isEmpty()) {
            syncAll();
        }
        return institutions;
    }

    public Optional<AydesInstitution> institution(String id) {
        return Optional.ofNullable(id == null ? null : institutions().get(id));
    }

    public String institutionName(String id) {
        return institution(id).map(AydesInstitution::name).orElse(id);
    }

    public String teamName(String teamId) {
        return teamId == null ? null : teamNames.getOrDefault(teamId, teamId);
    }

    /** Communication group of an institution; unknown institutions get their own group. */
    public String groupOf(String institutionId) {
        return institution(institutionId).map(AydesInstitution::groupCode).orElse("UNKNOWN:" + institutionId);
    }

    public List<AydesIncident> incidents() {
        if (incidents.isEmpty()) {
            syncAll();
        }
        return incidents;
    }

    /** Common incident id used for products when the user did not pick one. */
    public String defaultIncidentId() {
        return incidents().stream().filter(i -> "ACTIVE".equals(i.status())).map(AydesIncident::commonIncidentId)
                .findFirst().orElse("NONE");
    }

    public Optional<AydesSymbolSet> symbolSet() {
        if (symbolSet == null) {
            syncAll();
        }
        return Optional.ofNullable(symbolSet);
    }

    public boolean isKnownSymbol(String code) {
        return symbolSet().map(s -> s.symbols().stream().anyMatch(x -> x.code().equals(code))).orElse(false);
    }

    /** Fresh copy if possible, otherwise the cached copy flagged as stale. */
    public CachedLayer layer(String layerId) {
        if (!LAYERS.contains(layerId)) {
            throw new IllegalArgumentException("Unknown layer " + layerId);
        }
        CachedLayer cached = layers.get(layerId);
        Instant now = clock.instant();
        if (cached != null && !cached.stale() && cached.syncedAt().plus(LAYER_TTL).isAfter(now)) {
            return cached;
        }
        try {
            CachedLayer fresh = new CachedLayer(layerId, aydes.layer(layerId), now, false);
            layers.put(layerId, fresh);
            lastSync.put("layer:" + layerId, now);
            return fresh;
        } catch (AydesUnavailableException e) {
            lastError.put("layer:" + layerId, e.getMessage());
            if (cached == null) {
                throw e;
            }
            return new CachedLayer(layerId, cached.data(), cached.syncedAt(), true);
        }
    }

    public Map<String, Object> status() {
        return Map.of("lastSync", new TreeMap<>(lastSync), "lastError", new TreeMap<>(lastError),
                "institutions", institutions.size(), "incidents", incidents.size(),
                "symbols", symbolSet == null ? 0 : symbolSet.symbols().size(), "cachedLayers", layers.keySet());
    }
}
