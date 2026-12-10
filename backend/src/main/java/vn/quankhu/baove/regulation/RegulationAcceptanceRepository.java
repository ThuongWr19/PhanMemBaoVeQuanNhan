package vn.quankhu.baove.regulation;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RegulationAcceptanceRepository extends JpaRepository<RegulationAcceptance, Long> {
    boolean existsBySoldierIdAndRegulationId(Long soldierId, Long regulationId);
}