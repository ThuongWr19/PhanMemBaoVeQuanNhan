package vn.quankhu.baove.schedule;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/public/weekend")
public class WeekendController {
    private final WeekendScheduleService service;

    public WeekendController(WeekendScheduleService service) {
        this.service = service;
    }

    /**
     * Giữ nguyên hình dạng JSON cũ (active/serverTime/startAt/endAt/timezone)
     * để app bản cũ không vỡ. Thêm machineCode (tùy chọn) để trả khung
     * HIỆU LỰC theo đúng đơn vị của máy (kể cả ngoại lệ mở thêm / hủy khung).
     */
    @GetMapping("/active")
    public Map<String, Object> active(
            @RequestParam(value = "machineCode", required = false) String machineCode) {
        return service.publicState(machineCode, Instant.now());
    }
}