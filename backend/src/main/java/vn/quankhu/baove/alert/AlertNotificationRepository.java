package vn.quankhu.baove.alert;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface AlertNotificationRepository extends JpaRepository<AlertNotification, Long> {
    List<AlertNotification> findByAlertIdAndReadAtIsNull(Long alertId);

    List<AlertNotification> findByAlertIdAndOfficerIdAndReadAtIsNull(Long alertId, Long officerId);

    @Query("""
            SELECT n FROM AlertNotification n
            WHERE n.readAt IS NULL AND n.remindAt IS NOT NULL
              AND n.remindAt <= :due AND n.remindCount < :maxCount
            ORDER BY n.remindAt ASC
            """)
    List<AlertNotification> findRemindDue(@Param("due") Instant due, @Param("maxCount") int maxCount);
}