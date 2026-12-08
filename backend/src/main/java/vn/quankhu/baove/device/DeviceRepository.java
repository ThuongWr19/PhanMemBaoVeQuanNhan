package vn.quankhu.baove.device;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, Long> {
    Optional<Device> findByMachineCode(String machineCode);
    long countByActiveTrue();
    Optional<Device> findFirstBySoldierIdOrderByIdDesc(Long soldierId);
}