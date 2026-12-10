package vn.quankhu.baove.schedule;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.command.CommandQueue;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.schedule.dto.CreateExceptionRequest;
import vn.quankhu.baove.schedule.dto.ScheduleDto;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Nguồn sự thật duy nhất về "khung bảo vệ":
 *  - Khung REGULAR toàn hệ thống do job tự sinh (đúng múi giờ quân khu).
 *  - Khung REGULAR/EXTRA/SUSPENSION theo đơn vị do CB2/QT tạo.
 *  - SUSPENSION phủ thời điểm nào thì thời điểm đó KHÔNG hoạt động.
 */
@Service
public class WeekendScheduleService {
    private static final Logger log = LoggerFactory.getLogger(WeekendScheduleService.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final WeekendWindowRepository repo;
    private final UnitRepository unitRepo;
    private final OfficerRepository officerRepo;
    private final OfficerUnitAccessService unitAccess;
    private final CommandQueue commandQueue;
    private final JdbcTemplate jdbc;

    public WeekendScheduleService(WeekendWindowRepository repo,
                                  UnitRepository unitRepo,
                                  OfficerRepository officerRepo,
                                  OfficerUnitAccessService unitAccess,
                                  CommandQueue commandQueue,
                                  JdbcTemplate jdbc) {
        this.repo = repo;
        this.unitRepo = unitRepo;
        this.officerRepo = officerRepo;
        this.unitAccess = unitAccess;
        this.commandQueue = commandQueue;
        this.jdbc = jdbc;
    }

    public record WindowState(boolean active, Instant start, Instant end) {}

    // ==================== TRẠNG THÁI KHUNG ====================

    public WindowState stateAt(Long unitId, Instant t) {
        List<WeekendWindow> covering = repo.findCovering(t, unitId);

        // 1) Có lệnh HỦY khung phủ thời điểm này → tắt, không cần xét thêm
        for (WeekendWindow w : covering) {
            if (w.getKind() == WeekendKind.SUSPENSION) {
                return new WindowState(false, null, null);
            }
        }

        // 2) Khung REGULAR/EXTRA phủ thời điểm này (chọn khung kết thúc muộn nhất)
        Optional<WeekendWindow> best = covering.stream()
                .filter(w -> w.getKind() != WeekendKind.SUSPENSION)
                .max(Comparator.comparing(WeekendWindow::getEndAt));
        if (best.isPresent()) {
            return new WindowState(true, best.get().getStartAt(), best.get().getEndAt());
        }

        // 3) Fallback mặc định: 00:00 T7 → 23:59:59 CN (múi giờ quân khu)
        ZonedDateTime now = t.atZone(ZONE);
        DayOfWeek dow = now.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
            ZonedDateTime sat = now.with(DayOfWeek.SATURDAY).with(LocalTime.MIN);
            ZonedDateTime end = sat.plusDays(1).with(LocalTime.of(23, 59, 59));
            return new WindowState(true, sat.toInstant(), end.toInstant());
        }
        return new WindowState(false, null, null);
    }

    public Instant windowStart(Long unitId, Instant t) {
        WindowState s = stateAt(unitId, t);
        return s.active() ? s.start() : null;
    }

    public String windowKey(Long unitId, Instant t) {
        Instant start = windowStart(unitId, t);
        return start == null ? null : "FRAME_" + start.toEpochMilli();
    }

    private boolean suspendedAt(Long unitId, Instant t) {
        return repo.findCovering(t, unitId).stream()
                .anyMatch(w -> w.getKind() == WeekendKind.SUSPENSION);
    }

    private Instant[] defaultNextWeekend(Instant t) {
        ZonedDateTime now = t.atZone(ZONE);
        int daysToSat = (DayOfWeek.SATURDAY.getValue() - now.getDayOfWeek().getValue() + 7) % 7;
        if (daysToSat == 0) daysToSat = 7;
        ZonedDateTime sat = now.plusDays(daysToSat).with(LocalTime.MIN);
        ZonedDateTime end = sat.plusDays(1).with(LocalTime.of(23, 59, 59));
        return new Instant[]{sat.toInstant(), end.toInstant()};
    }

    /** Khung SẮP diễn ra kế tiếp, bỏ qua khung đã bị HỦY phủ lên đầu khung. */
    private Instant[] nextWindow(Long unitId, Instant t) {
        List<Instant[]> cands = new ArrayList<>();
        for (WeekendWindow w : repo.findUpcoming(t, unitId)) {
            cands.add(new Instant[]{w.getStartAt(), w.getEndAt()});
        }
        cands.add(defaultNextWeekend(t));
        cands.sort(Comparator.comparing(c -> c[0]));
        for (Instant[] c : cands) {
            if (!suspendedAt(unitId, c[0].plusSeconds(60))) return c;
        }
        return cands.get(cands.size() - 1);
    }

    /** Dùng cho /api/public/weekend/active (app quân nhân + app cán bộ). */
    public Map<String, Object> publicState(String machineCode, Instant t) {
        Long unitId = null;
        if (machineCode != null && !machineCode.isBlank()) {
            unitId = unitOfMachine(machineCode.trim());
        }
        WindowState s = stateAt(unitId, t);
        Instant start;
        Instant end;
        if (s.active()) {
            start = s.start();
            end = s.end();
        } else {
            Instant[] nw = nextWindow(unitId, t);
            start = nw[0];
            end = nw[1];
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("active", s.active());
        out.put("serverTime", t.toString());
        out.put("startAt", start.toString());
        out.put("endAt", end.toString());
        out.put("timezone", ZONE.getId());
        return out;
    }

    private Long unitOfMachine(String machineCode) {
        try {
            return jdbc.queryForObject(
                    "SELECT s.unit_id FROM devices d JOIN soldiers s ON s.id = d.soldier_id WHERE d.machine_code = ?",
                    Long.class, machineCode);
        } catch (Exception e) {
            return null;
        }
    }

    // ==================== CB2/QT: danh sách & ngoại lệ ====================

    public List<ScheduleDto> listForOfficer(Long officerId, Long unitId) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
        if (unitId != null) unitAccess.requireUnitAllowed(access, unitId);

        List<Long> ids;
        if (unitId != null) {
            ids = new ArrayList<>(subtreeIds(unitId));
        } else if (access.allAccess()) {
            ids = unitRepo.findByActiveTrueOrderByPathAsc().stream().map(Unit::getId).toList();
        } else {
            ids = new ArrayList<>(access.allowedUnitIds());
        }

        List<WeekendWindow> rows = ids.isEmpty() ? repo.findGlobalActive() : repo.findForUnits(ids);
        return rows.stream().map(this::toDto).toList();
    }

    @Transactional
    public ScheduleDto createException(Long officerId, CreateExceptionRequest req) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        WeekendKind kind;
        try {
            kind = WeekendKind.valueOf(String.valueOf(req.kind()).trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại khung không hợp lệ");
        }
        if (kind == WeekendKind.REGULAR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Khung REGULAR do hệ thống tự sinh, không tạo thủ công");
        }

        Instant start = parseIso(req.startAt(), "startAt");
        Instant end = parseIso(req.endAt(), "endAt");
        if (!end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kết thúc phải sau bắt đầu");
        }

        if (req.unitId() != null) {
            unitAccess.requireUnitAllowed(access, req.unitId());
        } else if (!access.allAccess()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ QT được tạo khung toàn hệ thống");
        }

        WeekendWindow w = new WeekendWindow();
        w.setUnitId(req.unitId());
        w.setKind(kind);
        w.setStartAt(start);
        w.setEndAt(end);
        w.setReason(req.reason() == null || req.reason().isBlank()
                ? "Không có lý do cụ thể" : req.reason().trim());
        w.setCreatedBy(officerId);
        w = repo.save(w);

        pushSyncSchedule(req.unitId());
        log.info("[SCHEDULE] {} unit={} {} -> {} by {}", kind, req.unitId(), start, end, officerId);
        return toDto(w);
    }

    @Transactional
    public ScheduleDto deactivate(Long officerId, Long windowId) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
        WeekendWindow w = repo.findById(windowId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Khung không tồn tại"));
        if (w.getUnitId() != null) {
            unitAccess.requireUnitAllowed(access, w.getUnitId());
        } else if (!access.allAccess()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ QT được sửa khung toàn hệ thống");
        }
        w.setActive(false);
        repo.save(w);
        pushSyncSchedule(w.getUnitId());
        log.info("[SCHEDULE] deactivate window={} by {}", windowId, officerId);
        return toDto(w);
    }

    /** Ra lệnh SYNC_SCHEDULE cho mọi máy thuộc đơn vị (và cấp dưới). */
    private void pushSyncSchedule(Long unitId) {
        List<Long> deviceIds;
        if (unitId == null) {
            deviceIds = jdbc.queryForList("SELECT id FROM devices WHERE active = true", Long.class);
        } else {
            Set<Long> ids = subtreeIds(unitId);
            if (ids.isEmpty()) return;
            String ph = String.join(",", Collections.nCopies(ids.size(), "?"));
            deviceIds = jdbc.queryForList(
                    "SELECT d.id FROM devices d JOIN soldiers s ON s.id = d.soldier_id "
                            + "WHERE d.active = true AND s.unit_id IN (" + ph + ")",
                    Long.class, ids.toArray());
        }
        for (Long id : deviceIds) {
            commandQueue.push(id, "SYNC_SCHEDULE", "{}");
            log.info("[SCHEDULE] push SYNC_SCHEDULE to device={}", id);
        }
    }

    private Set<Long> subtreeIds(Long unitId) {
        Set<Long> out = new HashSet<>();
        Unit base = unitRepo.findById(unitId).orElse(null);
        if (base == null || base.getPath() == null) {
            out.add(unitId);
            return out;
        }
        for (Unit u : unitRepo.findByActiveTrueOrderByPathAsc()) {
            if (u.getPath() == null) continue;
            if (u.getPath().equals(base.getPath()) || u.getPath().startsWith(base.getPath() + ".")) {
                out.add(u.getId());
            }
        }
        return out;
    }

    private ScheduleDto toDto(WeekendWindow w) {
        String unitName = null;
        if (w.getUnitId() != null) {
            unitName = unitRepo.findById(w.getUnitId()).map(Unit::getName).orElse(null);
        }
        String creator = null;
        if (w.getCreatedBy() != null) {
            creator = officerRepo.findById(w.getCreatedBy()).map(Officer::getFullName).orElse(null);
        }
        return new ScheduleDto(w.getId(), w.getUnitId(), unitName, w.getKind().name(),
                w.getStartAt(), w.getEndAt(), w.getReason(), w.isActive(), creator);
    }

    private Instant parseIso(String v, String field) {
        if (v == null || v.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu " + field);
        }
        try {
            return Instant.parse(v.trim());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " không đúng định dạng ISO-8601");
        }
    }

    // ==================== JOB TỰ SINH KHUNG REGULAR ====================

    @EventListener(ApplicationReadyEvent.class)
    public void initOnStartup() {
        ensureRegularWindows();
    }

    /** 01:00 sáng thứ Hai hằng tuần: sinh khung cho cuối tuần kế tiếp. */
    @Scheduled(cron = "0 0 1 * * MON", zone = "Asia/Ho_Chi_Minh")
    public void weeklyEnsure() {
        ensureRegularWindows();
    }

    private synchronized void ensureRegularWindows() {
        ZonedDateTime now = ZonedDateTime.now(ZONE);
        ZonedDateTime sat = now.with(DayOfWeek.SATURDAY).with(LocalTime.MIN);
        if (sat.isBefore(now)) sat = sat.plusWeeks(1);
        
        // Kiểm tra xem khung này tuần này đã có chưa
        Instant start = sat.toInstant();
        Instant end = sat.plusDays(1).with(LocalTime.of(23, 59, 59)).toInstant();
        
        // Chỉ tạo nếu chưa có khung nào phủ thời điểm này
        List<WeekendWindow> existing = repo.findCovering(start, null);
        boolean hasRegular = existing.stream()
            .anyMatch(w -> w.getKind() == WeekendKind.REGULAR && w.getUnitId() == null);
        
        if (!hasRegular) {
            createIfMissing(sat);
        }
    }

    private void createIfMissing(ZonedDateTime sat) {
        Instant start = sat.toInstant();
        if (repo.existsByKindAndStartAtAndUnitIdIsNull(WeekendKind.REGULAR, start)) return;
        WeekendWindow w = new WeekendWindow();
        w.setUnitId(null);
        w.setKind(WeekendKind.REGULAR);
        w.setStartAt(start);
        w.setEndAt(sat.plusDays(1).with(LocalTime.of(23, 59, 59)).toInstant());
        w.setReason("Khung cuối tuần mặc định (hệ thống tự sinh)");
        repo.save(w);
        log.info("[SCHEDULE] auto-create REGULAR window {} -> {}", w.getStartAt(), w.getEndAt());
    }
}