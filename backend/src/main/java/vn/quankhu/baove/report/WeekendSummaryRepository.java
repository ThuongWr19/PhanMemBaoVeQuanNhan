package vn.quankhu.baove.report;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WeekendSummaryRepository extends JpaRepository<WeekendSummary, Long> {
    
    Optional<WeekendSummary> findByUnitIdAndPeriodStart(Long unitId, Instant periodStart);
    
    @Query("""
        SELECT ws FROM WeekendSummary ws
        WHERE ws.unitId = :unitId
          AND ws.periodStart >= :from
          AND ws.periodStart <= :to
        ORDER BY ws.periodStart DESC
        """)
    List<WeekendSummary> findByUnitIdAndPeriodBetween(
        @Param("unitId") Long unitId,
        @Param("from") Instant from,
        @Param("to") Instant to
    );
    
    @Query("""
        SELECT DISTINCT ws.periodStart FROM WeekendSummary ws
        WHERE ws.unitId = :unitId
        ORDER BY ws.periodStart DESC
        """)
    List<Instant> findDistinctPeriods(@Param("unitId") Long unitId);
}