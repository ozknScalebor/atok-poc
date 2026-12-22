package dev.atok.server.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, String> {

    List<Device> findByUserIdOrderByCreatedAtAsc(String userId);

    Optional<Device> findByUserIdAndDeviceId(String userId, String deviceId);

    List<Device> findByStatusOrderByCreatedAtAsc(Device.Status status);
}
