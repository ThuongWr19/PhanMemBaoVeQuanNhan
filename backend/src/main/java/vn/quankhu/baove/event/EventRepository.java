package vn.quankhu.baove.event;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {
    Optional<Event> findByEventCode(String eventCode);
    boolean existsByDeviceIdAndEventTypeAndOccurredAtAfter(Long deviceId, EventType eventType, Instant after);
}