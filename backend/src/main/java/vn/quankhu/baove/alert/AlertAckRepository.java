package vn.quankhu.baove.alert;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AlertAckRepository extends JpaRepository<AlertAck, Long> {
    Optional<AlertAck> findByAlertId(Long alertId);

    
}