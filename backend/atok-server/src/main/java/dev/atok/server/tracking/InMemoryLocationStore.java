package dev.atok.server.tracking;

import dev.atok.server.shared.AtokProperties;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryLocationStore implements LocationStore {

    private final Map<String, PositionRecord> latest = new ConcurrentHashMap<>();
    private final Map<String, Deque<PositionRecord>> history = new ConcurrentHashMap<>();
    private final int historyPerUser;

    public InMemoryLocationStore(AtokProperties props) {
        this.historyPerUser = Math.max(10, props.tracking().historyPerUser());
    }

    @Override
    public Optional<PositionRecord> put(PositionRecord r) {
        Deque<PositionRecord> h = history.computeIfAbsent(r.personnelId(), k -> new ArrayDeque<>());
        synchronized (h) {
            h.addLast(r);
            while (h.size() > historyPerUser) {
                h.removeFirst();
            }
        }
        PositionRecord[] previous = new PositionRecord[1];
        latest.compute(r.personnelId(), (k, old) -> {
            previous[0] = old;
            return old == null || !old.recordedAt().isAfter(r.recordedAt()) ? r : old;
        });
        return Optional.ofNullable(previous[0]);
    }

    @Override
    public Optional<PositionRecord> latest(String personnelId) {
        return Optional.ofNullable(latest.get(personnelId));
    }

    @Override
    public Collection<PositionRecord> allLatest() {
        return latest.values();
    }

    @Override
    public List<PositionRecord> history(String personnelId, Instant from, Instant to) {
        Deque<PositionRecord> h = history.get(personnelId);
        if (h == null) {
            return List.of();
        }
        synchronized (h) {
            return h.stream()
                    .filter(r -> (from == null || !r.recordedAt().isBefore(from)) && (to == null || !r.recordedAt().isAfter(to)))
                    .sorted((a, b) -> a.recordedAt().compareTo(b.recordedAt()))
                    .toList();
        }
    }

    @Override
    public int size() {
        return latest.size();
    }
}
