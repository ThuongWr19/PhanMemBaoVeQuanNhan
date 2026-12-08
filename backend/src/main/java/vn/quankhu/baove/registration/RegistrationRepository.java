package vn.quankhu.baove.registration;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    List<Registration> findByStatusOrderByCreatedAtDesc(RegistrationStatus status);
    List<Registration> findTop100ByOrderByCreatedAtDesc();
    Optional<Registration> findByDeviceId(Long deviceId);
    long countByStatus(RegistrationStatus status);
    Optional<Registration> findFirstBySoldierIdOrderByIdDesc(Long soldierId);
}