package vn.quankhu.baove.heartbeat;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HeartbeatRepository extends JpaRepository<Heartbeat, Long> {
    Optional<Heartbeat> findFirstByDeviceIdOrderByIdDesc(Long deviceId);
}