package vn.quankhu.baove.fieldcheck;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.fieldcheck.dto.FieldCheckDto;
import vn.quankhu.baove.fieldcheck.dto.FieldCheckRequest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Base64;
import java.util.List;

@Service
public class FieldCheckService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final FieldCheckRepository repo;
    private final DeviceRepository deviceRepo;
    private final JdbcTemplate jdbc;
    private final OfficerUnitAccessService unitAccess;

    @Value("${app.device.machine-code-secret}")
    private String machineSecret;

    public FieldCheckService(FieldCheckRepository repo,
                             DeviceRepository deviceRepo,
                             JdbcTemplate jdbc,
                             OfficerUnitAccessService unitAccess) {
        this.repo = repo;
        this.deviceRepo = deviceRepo;
        this.jdbc = jdbc;
        this.unitAccess = unitAccess;
    }

    @Transactional
    public FieldCheckDto record(Long officerId, FieldCheckRequest req) {
        if (req.machineCode() == null || req.machineCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu machineCode");
        }
        Device d = findDevice(officerId, req.machineCode());

        // Kết luận do server quyết định, app không tự nhận là OK được:
        // không có chữ ký = chỉ tra mã bằng tay; chữ ký sai = QR giả hoặc QR cũ.
        boolean hasSig = req.qrSignature() != null && !req.qrSignature().isBlank();
        boolean sigOk = hasSig && sign(machineSecret, d.getMachineCode()).equals(req.qrSignature().trim());

        String result = req.result() == null || req.result().isBlank()
                ? "OK"
                : req.result().trim().toUpperCase();
        if (!List.of("OK", "MISMATCH", "MANUAL", "OFFLINE").contains(result)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "result không hợp lệ");
        }
        if (!sigOk && ("OK".equals(result) || "MANUAL".equals(result))) {
            result = hasSig ? "MISMATCH" : "MANUAL";
        }

        FieldCheck fc = new FieldCheck();
        fc.setDeviceId(d.getId());
        fc.setOfficerId(officerId);
        fc.setResult(result);
        fc.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());
        fc = repo.save(fc);
        return toDto(fc, protectionLastFrame(d));
    }

    public FieldCheckDto latest(Long officerId, String machineCode) {
        Device d = findDevice(officerId, machineCode);
        return repo.findTopByDeviceIdOrderByIdDesc(d.getId())
                .map(fc -> toDto(fc, null))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chưa có lần kiểm tra nào"));
    }

    public List<FieldCheckDto> history(Long officerId, String machineCode) {
        Device d = findDevice(officerId, machineCode);
        return repo.findTop20ByDeviceIdOrderByIdDesc(d.getId()).stream().map(fc -> toDto(fc, null)).toList();
    }

    /** Cán bộ chỉ kiểm tra được máy thuộc đơn vị mình quản lý. */
    private Device findDevice(Long officerId, String machineCode) {
        Device d = deviceRepo.findByMachineCode(machineCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thiết bị"));
        List<Long> unit = jdbc.queryForList("SELECT unit_id FROM soldiers WHERE id = ?", Long.class, d.getSoldierId());
        unitAccess.requireUnitAllowed(unitAccess.resolve(officerId), unit.isEmpty() ? null : unit.get(0));
        return d;
    }

    /** Tóm tắt khung 00:00 T7 - hết CN gần nhất ĐÃ KẾT THÚC. */
    private String protectionLastFrame(Device d) {
        if (!d.isActive()) return "Máy đã ngừng quản lý";

        // Thứ Hai của tuần này = lúc khung gần nhất vừa kết thúc
        LocalDate monday = LocalDate.now(ZONE).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Timestamp from = Timestamp.from(monday.minusDays(2).atStartOfDay(ZONE).toInstant());
        Timestamp to = Timestamp.from(monday.atStartOfDay(ZONE).toInstant());

        int breaks = count("""
                SELECT count(*) FROM events
                WHERE device_id = ? AND occurred_at >= ? AND occurred_at < ?
                  AND event_type::text IN ('VPN_OFF','ADMIN_OFF','APP_REMOVED_UNAUTH','HEARTBEAT_LOST_15','PROTECT_LATE_60')
                """, d.getId(), from, to);
        if (breaks > 0) return "Bảo vệ bị ngắt " + breaks + " lần khung trước";

        int alive = count("""
                SELECT count(*) FROM heartbeats
                WHERE device_id = ? AND received_at >= ? AND received_at < ? AND vpn_status = 'ON'
                """, d.getId(), from, to);
        return alive > 0 ? "Bảo vệ bật đủ khung trước" : "Không có tín hiệu bảo vệ khung trước";
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private FieldCheckDto toDto(FieldCheck fc, String protection) {
        List<String[]> rows = jdbc.query("""
                SELECT d.machine_code, s.full_name, u.name, o.full_name,
                       concat_ws(' ', d.brand, d.model), d.imei,
                       (SELECT r.status::text FROM registrations r WHERE r.device_id = d.id ORDER BY r.id DESC LIMIT 1)
                FROM field_checks f
                JOIN devices d ON d.id = f.device_id
                LEFT JOIN soldiers s ON s.id = d.soldier_id
                LEFT JOIN units u ON u.id = s.unit_id
                LEFT JOIN officers o ON o.id = f.officer_id
                WHERE f.id = ?
                """,
                (rs, i) -> new String[]{
                        rs.getString(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5),
                        rs.getString(6),
                        rs.getString(7)
                },
                fc.getId());

        String[] info = rows.isEmpty()
                ? new String[7]
                : rows.get(0);

        return new FieldCheckDto(
                fc.getId(),
                fc.getDeviceId(),
                info[0],   // machineCode
                info[1],   // soldierName
                info[2],   // unitName
                fc.getResult(),
                fc.getNote(),
                info[3],   // officerName
                fc.getCheckedAt(),
                info[4],   // deviceModel
                info[5],   // imei
                info[6],   // registrationStatus
                protection);
    }

    /** Phải trùng cách ký trong RegistrationService (base64url, không padding). */
    static String sign(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Không tính được HMAC", e);
        }
    }
}
