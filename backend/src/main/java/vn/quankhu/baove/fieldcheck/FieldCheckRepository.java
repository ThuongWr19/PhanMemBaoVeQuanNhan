package vn.quankhu.baove.fieldcheck;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FieldCheckRepository extends JpaRepository<FieldCheck, Long> {
    Optional<FieldCheck> findTopByDeviceIdOrderByIdDesc(Long deviceId);
    List<FieldCheck> findTop20ByDeviceIdOrderByIdDesc(Long deviceId);
}