package vn.quankhu.baove;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.quankhu.baove.alert.AlertRepository;
import vn.quankhu.baove.alert.AlertStatus;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.registration.RegistrationRepository;
import vn.quankhu.baove.registration.RegistrationStatus;
import vn.quankhu.baove.soldier.SoldierRepository;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/dashboard")
public class DashboardController {

    private final SoldierRepository soldierRepo;
    private final DeviceRepository deviceRepo;
    private final AlertRepository alertRepo;
    private final RegistrationRepository registrationRepo;

    public DashboardController(SoldierRepository soldierRepo,
                               DeviceRepository deviceRepo,
                               AlertRepository alertRepo,
                               RegistrationRepository registrationRepo) {
        this.soldierRepo = soldierRepo;
        this.deviceRepo = deviceRepo;
        this.alertRepo = alertRepo;
        this.registrationRepo = registrationRepo;
    }

    @GetMapping("/stats")
    public Map<String, Long> getStats() {
        Map<String, Long> stats = new HashMap<>();
        stats.put("totalSoldiers", soldierRepo.count());
        stats.put("activeDevices", deviceRepo.countByActiveTrue());
        stats.put("pendingAlerts", alertRepo.countByStatus(AlertStatus.NEW));
        stats.put("pendingRegistrations", registrationRepo.countByStatus(RegistrationStatus.PENDING));
        return stats;
    }
}