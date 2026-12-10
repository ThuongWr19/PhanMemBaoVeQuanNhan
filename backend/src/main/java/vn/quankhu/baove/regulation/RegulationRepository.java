package vn.quankhu.baove.regulation;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RegulationRepository extends JpaRepository<Regulation, Long> {
    Optional<Regulation> findFirstByActiveTrueOrderByEffectiveFromDesc();
    Optional<Regulation> findByVersionAndActiveTrue(String version);
}