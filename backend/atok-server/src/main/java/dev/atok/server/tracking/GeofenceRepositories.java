package dev.atok.server.tracking;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public final class GeofenceRepositories {

    private GeofenceRepositories() {
    }

    public interface GeofenceRepository extends JpaRepository<Geofence, String> {
        List<Geofence> findByActiveTrue();
    }

    public interface GeofenceAlertRepository extends JpaRepository<GeofenceAlert, String> {
        List<GeofenceAlert> findAllByOrderByOccurredAtDesc(Pageable pageable);
    }
}
