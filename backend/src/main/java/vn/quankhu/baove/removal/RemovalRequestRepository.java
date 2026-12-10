package vn.quankhu.baove.removal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RemovalRequestRepository extends JpaRepository<RemovalRequest, Long> {

    List<RemovalRequest> findTop200ByOrderByIdDesc();

    List<RemovalRequest> findTop200ByStatusOrderByIdDesc(RemovalStatus status);

    boolean existsByDeviceIdAndStatus(Long deviceId, RemovalStatus status);

    Optional<RemovalRequest> findFirstByDeviceIdAndStatusOrderByIdDesc(Long deviceId, RemovalStatus status);
}