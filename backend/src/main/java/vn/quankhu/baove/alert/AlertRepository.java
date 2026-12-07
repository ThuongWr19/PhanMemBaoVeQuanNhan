package vn.quankhu.baove.alert;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AlertRepository extends JpaRepository<Alert, Long> {
    List<Alert> findByAssignedToAndStatusOrderByCreatedAtDesc(Long assignedTo, AlertStatus status);
    List<Alert> findByAssignedToOrderByCreatedAtDesc(Long assignedTo);
    List<Alert> findByStatusOrderByCreatedAtDesc(AlertStatus status);
    List<Alert> findTop100ByOrderByCreatedAtDesc();

    List<Alert> findByEscalatedToAndStatusOrderByCreatedAtDesc(Long escalatedTo, AlertStatus status);
    long countByStatus(AlertStatus status);
}