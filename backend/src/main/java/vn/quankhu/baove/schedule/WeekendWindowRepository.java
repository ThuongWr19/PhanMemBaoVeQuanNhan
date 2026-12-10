package vn.quankhu.baove.schedule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface WeekendWindowRepository extends JpaRepository<WeekendWindow, Long> {

    /** Các khung (toàn hệ thống + của đúng đơn vị) đang phủ thời điểm t. */
    @Query("""
            SELECT w FROM WeekendWindow w
            WHERE w.active = true AND w.startAt <= :t AND w.endAt >= :t
              AND (w.unitId IS NULL OR w.unitId = :unitId)
            """)
    List<WeekendWindow> findCovering(@Param("t") Instant t, @Param("unitId") Long unitId);

    /** Các khung sắp tới (REGULAR/EXTRA), dùng tính "khung kế tiếp" cho app. */
    @Query("""
        SELECT w FROM WeekendWindow w
        WHERE w.active = true AND w.startAt > :t
        AND (w.unitId IS NULL OR w.unitId = :unitId)
        AND (w.kind = 'REGULAR' OR w.kind = 'EXTRA')
        ORDER BY w.startAt ASC
        """)
        List<WeekendWindow> findUpcoming(@Param("t") Instant t, @Param("unitId") Long unitId);

    @Query("""
            SELECT w FROM WeekendWindow w
            WHERE w.active = true AND (w.unitId IS NULL OR w.unitId IN :unitIds)
            ORDER BY w.startAt DESC
            """)
    List<WeekendWindow> findForUnits(@Param("unitIds") List<Long> unitIds);

    @Query("SELECT w FROM WeekendWindow w WHERE w.active = true AND w.unitId IS NULL ORDER BY w.startAt DESC")
    List<WeekendWindow> findGlobalActive();

    boolean existsByKindAndStartAtAndUnitIdIsNull(WeekendKind kind, Instant startAt);
}