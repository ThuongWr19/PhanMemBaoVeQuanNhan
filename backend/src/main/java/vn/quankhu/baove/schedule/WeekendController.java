package vn.quankhu.baove.schedule;

import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.Map;

@RestController
@RequestMapping("/api/public/weekend")
public class WeekendController {

    // Mặc định: 00:00 T7 → 23:59 CN theo múi giờ quân khu (UTC+7)
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @GetMapping("/active")
    public Map<String, Object> active() {
        ZonedDateTime now = ZonedDateTime.now(ZONE);
        DayOfWeek dow = now.getDayOfWeek();
        boolean active = (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY);

        // Tính khung hiện tại hoặc khung tiếp theo
        ZonedDateTime start, end;
        if (active) {
            // Đang trong khung → tính đến 23:59 CN
            ZonedDateTime thisSaturday = now.with(DayOfWeek.SATURDAY)
                    .with(LocalTime.MIN);
            start = thisSaturday;
            end = thisSaturday.plusDays(2).with(LocalTime.of(23, 59, 59));
        } else {
            // Ngoài khung → tính khung T7 tiếp theo
            int daysToSat = (DayOfWeek.SATURDAY.getValue() - dow.getValue() + 7) % 7;
            if (daysToSat == 0) daysToSat = 7;
            start = now.plusDays(daysToSat).with(LocalTime.MIN);
            end = start.plusDays(2).with(LocalTime.of(23, 59, 59));
        }

        return Map.of(
                "active", active,
                "serverTime", now.toInstant().toString(),
                "startAt", start.toInstant().toString(),
                "endAt", end.toInstant().toString(),
                "timezone", ZONE.getId()
        );
    }
}