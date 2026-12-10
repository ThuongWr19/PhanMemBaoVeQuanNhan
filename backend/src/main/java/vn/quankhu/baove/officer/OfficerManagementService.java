package vn.quankhu.baove.officer;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.officer.dto.CreateOfficerRequest;
import vn.quankhu.baove.officer.dto.OfficerDto;
import vn.quankhu.baove.officer.dto.UpdateOfficerRequest;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class OfficerManagementService {
    private final OfficerRepository repo;
    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public OfficerManagementService(OfficerRepository repo, JdbcTemplate jdbc) {
        this.repo = repo;
        this.jdbc = jdbc;
    }

    public List<OfficerDto> list() {
        return jdbc.query("""
                SELECT o.id, o.username, o.full_name, o.role, o.unit_id, u.name AS unit_name,
                       o.status, o.otp_enabled, o.must_change_password
                FROM officers o LEFT JOIN units u ON u.id = o.unit_id
                ORDER BY o.id
                """, (rs, i) -> new OfficerDto(
                rs.getLong("id"), rs.getString("username"), rs.getString("full_name"),
                rs.getString("role"),
                rs.getObject("unit_id") == null ? null : rs.getLong("unit_id"),
                rs.getString("unit_name"), rs.getString("status"),
                rs.getBoolean("otp_enabled"), rs.getBoolean("must_change_password")));
    }

    @Transactional
    public OfficerDto create(CreateOfficerRequest req) {
        if (req.username() == null || req.username().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu username");
        if (req.tempPassword() == null || req.tempPassword().length() < 8)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu tạm tối thiểu 8 ký tự");
        if (repo.existsByUsername(req.username().trim()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username đã tồn tại");

        Officer o = new Officer();
        o.setUsername(req.username().trim());
        o.setFullName(req.fullName() == null ? req.username().trim() : req.fullName().trim());
        o.setRole(parseRole(req.role()));
        o.setUnitId(req.unitId());
        o.setStatus(OfficerStatus.ACTIVE);
        o.setPasswordHash(encoder.encode(req.tempPassword()));
        o.setMustChangePassword(true);
        o.setOtpEnabled(false);
        o = repo.save(o);
        return toDto(o);
    }

    @Transactional
    public OfficerDto update(Long id, UpdateOfficerRequest req) {
        Officer o = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Officer không tồn tại"));
        if (req.fullName() != null && !req.fullName().isBlank()) o.setFullName(req.fullName().trim());
        if (req.role() != null && !req.role().isBlank()) o.setRole(parseRole(req.role()));
        if (req.unitId() != null) o.setUnitId(req.unitId());
        o = repo.save(o);
        return toDto(o);
    }

    @Transactional
    public OfficerDto setStatus(Long id, OfficerStatus status) {
        Officer o = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Officer không tồn tại"));
        o.setStatus(status);
        o = repo.save(o);
        return toDto(o);
    }

    @Transactional
    public OfficerDto resetOtp(Long id) {
        Officer o = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Officer không tồn tại"));
        o.setOtpSecret(UUID.randomUUID().toString().replace("-", ""));
        o.setOtpEnabled(true);
        o = repo.save(o);
        return toDto(o);
    }

    private UserRole parseRole(String r) {
        try {
            return UserRole.valueOf(String.valueOf(r).trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vai trò không hợp lệ");
        }
    }

    private OfficerDto toDto(Officer o) {
        String unitName = null;
        if (o.getUnitId() != null) {
            unitName = jdbc.queryForObject("SELECT name FROM units WHERE id = ?", String.class, o.getUnitId());
        }
        return new OfficerDto(o.getId(), o.getUsername(), o.getFullName(),
                o.getRole().name(), o.getUnitId(), unitName, o.getStatus().name(),
                o.isOtpEnabled(), o.isMustChangePassword());
    }
}