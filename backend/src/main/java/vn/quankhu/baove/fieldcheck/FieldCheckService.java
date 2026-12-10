package vn.quankhu.baove.fieldcheck;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.fieldcheck.dto.FieldCheckDto;
import vn.quankhu.baove.fieldcheck.dto.FieldCheckRequest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class FieldCheckService {

    private final FieldCheckRepository repo;
    private final DeviceRepository deviceRepo;
    private final JdbcTemplate jdbc;

    @Value("${app.device.machine-code-secret}")
    private String machineSecret;

    public FieldCheckService(FieldCheckRepository repo,
                             DeviceRepository deviceRepo,
                             JdbcTemplate jdbc) {
        this.repo = repo;
        this.deviceRepo = deviceRepo;
        this.jdbc = jdbc;
    }

    @Transactional
    public FieldCheckDto record(Long officerId, FieldCheckRequest req) {
        if (req.machineCode() == null || req.machineCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu machineCode");
        }
        Device d = deviceRepo.findByMachineCode(req.machineCode().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thiết bị"));

        // Chữ ký QR sai thì không thể ghi nhận OK
        boolean sigOk = hmac(machineSecret, d.getMachineCode())
                .equalsIgnoreCase(String.valueOf(req.qrSignature()).trim());

        String result = req.result() == null || req.result().isBlank()
                ? (sigOk ? "OK" : "MISMATCH")
                : req.result().trim().toUpperCase();
        if (!sigOk && "OK".equals(result)) {
            result = "MISMATCH";
        }
        if (!List.of("OK", "MISMATCH", "OFFLINE").contains(result)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "result không hợp lệ");
        }

        FieldCheck fc = new FieldCheck();
        fc.setDeviceId(d.getId());
        fc.setOfficerId(officerId);
        fc.setResult(result);
        fc.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());
        fc = repo.save(fc);
        return toDto(fc);
    }

    public FieldCheckDto latest(String machineCode) {
        Device d = deviceRepo.findByMachineCode(machineCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thiết bị"));
        return repo.findTopByDeviceIdOrderByIdDesc(d.getId())
                .map(this::toDto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chưa có lần kiểm tra nào"));
    }

    public List<FieldCheckDto> history(String machineCode) {
        Device d = deviceRepo.findByMachineCode(machineCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thiết bị"));
        return repo.findTop20ByDeviceIdOrderByIdDesc(d.getId()).stream().map(this::toDto).toList();
    }

    private FieldCheckDto toDto(FieldCheck fc) {
        List<String[]> rows = jdbc.query("""
                SELECT d.machine_code, s.full_name, u.name, o.full_name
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
                        rs.getString(4)
                },
                fc.getId());

        String[] info = rows.isEmpty()
                ? new String[]{null, null, null, null}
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
                fc.getCheckedAt());
    }

    private static String hmac(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] d = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Không tính được HMAC", e);
        }
    }
}