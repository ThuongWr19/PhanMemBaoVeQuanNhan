package vn.quankhu.baove.roster;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** Đối chiếu thông tin đăng ký với quân số nhập từ Excel: số hiệu, họ tên, ngày sinh. */
@Service
public class RosterMatchService {

    private static final Logger log = LoggerFactory.getLogger(RosterMatchService.class);
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int NOTE_MAX = 500;

    private final RosterEntryRepository entryRepo;
    private final JdbcTemplate jdbc;

    public RosterMatchService(RosterEntryRepository entryRepo, JdbcTemplate jdbc) {
        this.entryRepo = entryRepo;
        this.jdbc = jdbc;
    }

    /** false = chưa nhập file quân số nào, chưa có gì để đối chiếu. */
    public boolean hasRoster() {
        return entryRepo.countByActiveTrue() > 0;
    }

    public Optional<RosterEntry> find(String serviceNumber) {
        return entryRepo.findByServiceNumberAndActiveTrue(serviceNumber);
    }

    /** Cùng cách chuẩn hóa với lúc đọc file Excel. */
    public static String normalizeServiceNumber(String s) {
        return s == null ? null : s.trim().toUpperCase(Locale.ROOT);
    }

    public static String notInRoster(String serviceNumber) {
        return cut("Số hiệu '" + serviceNumber + "' không có trong quân số");
    }

    /**
     * So thông tin khai với thông tin chính thức.
     * Họ tên không phân biệt hoa thường, dấu và khoảng trắng thừa. Ngày sinh bắt buộc trùng
     * nếu quân số có ghi; bỏ trống ngày sinh không được coi là khớp.
     *
     * @return null nếu khớp, ngược lại là lý do (chỉ dành cho cán bộ, không trả về cho người đăng ký)
     */
    public static String mismatchNote(String officialName, LocalDate officialBirth,
                                      String declaredName, LocalDate declaredBirth) {
        String official = normalizeName(officialName);
        boolean nameOk = !official.isEmpty() && official.equals(normalizeName(declaredName));
        boolean birthOk = officialBirth == null || officialBirth.equals(declaredBirth);
        if (nameOk && birthOk) return null;

        StringBuilder sb = new StringBuilder("Thông tin không khớp quân số.");
        if (!nameOk) {
            sb.append(" Họ tên khai '").append(declaredName)
                    .append("', quân số ghi '").append(officialName).append("'.");
        }
        if (!birthOk) {
            sb.append(" Ngày sinh khai ").append(declaredBirth == null ? "trống" : VN_DATE.format(declaredBirth))
                    .append(", quân số ghi ").append(VN_DATE.format(officialBirth)).append(".");
        }
        return cut(sb.toString());
    }

    /** Hồ sơ đã khớp thì lấy thông tin chính thức trong quân số, nhất là đơn vị để đúng cán bộ duyệt. */
    public void syncSoldier(Long soldierId) {
        jdbc.update("""
                UPDATE soldiers s
                SET full_name  = re.full_name,
                    birth_date = COALESCE(re.birth_date, s.birth_date),
                    rank       = COALESCE(NULLIF(re.rank, ''), s.rank),
                    position   = COALESCE(NULLIF(re.position, ''), s.position),
                    unit_id    = COALESCE(re.unit_id, s.unit_id),
                    phone      = COALESCE(NULLIF(s.phone, ''), re.phone),
                    updated_at = now()
                FROM roster_entries re
                WHERE s.id = ? AND re.service_number = s.service_number AND re.active = TRUE
                """, soldierId);
    }

    private record Open(long id, long soldierId, boolean match, String note, String serviceNumber,
                        String declaredName, LocalDate declaredBirth,
                        boolean inRoster, String officialName, LocalDate officialBirth) {}

    /**
     * Đối chiếu lại các hồ sơ CHƯA duyệt sau khi quân số thay đổi.
     * Hồ sơ đã duyệt hoặc đã từ chối là quyết định của cán bộ nên giữ nguyên.
     * Dùng JDBC vì quân số vừa được ghi bằng JDBC trong cùng giao dịch, đọc qua JPA sẽ gặp bản cũ trong cache.
     */
    @Transactional
    public void recheckOpenRegistrations() {
        List<Open> open = jdbc.query("""
                SELECT r.id, r.soldier_id, r.roster_match, r.roster_mismatch_note, s.service_number,
                       r.declared_full_name, r.declared_birth_date,
                       re.id IS NOT NULL AS in_roster, re.full_name, re.birth_date
                FROM registrations r
                JOIN soldiers s ON s.id = r.soldier_id
                LEFT JOIN roster_entries re ON re.service_number = s.service_number AND re.active = TRUE
                WHERE r.status::text IN ('PENDING','ROSTER_MISMATCH')
                  AND r.declared_full_name IS NOT NULL
                """, (rs, i) -> new Open(
                rs.getLong("id"), rs.getLong("soldier_id"),
                rs.getBoolean("roster_match"), rs.getString("roster_mismatch_note"), rs.getString("service_number"),
                rs.getString("declared_full_name"), rs.getObject("declared_birth_date", LocalDate.class),
                rs.getBoolean("in_roster"), rs.getString("full_name"), rs.getObject("birth_date", LocalDate.class)));

        int nowMatch = 0, nowMismatch = 0;
        for (Open o : open) {
            String note = o.inRoster()
                    ? mismatchNote(o.officialName(), o.officialBirth(), o.declaredName(), o.declaredBirth())
                    : notInRoster(o.serviceNumber());
            boolean match = note == null;
            if (match == o.match() && Objects.equals(note, o.note())) continue;

            jdbc.update("""
                    UPDATE registrations
                    SET roster_match = ?, roster_mismatch_note = ?, status = ?::registration_status, updated_at = now()
                    WHERE id = ?
                    """, match, note, match ? "PENDING" : "ROSTER_MISMATCH", o.id());
            if (match) {
                syncSoldier(o.soldierId());
                nowMatch++;
            } else if (o.match()) {
                nowMismatch++;
            }
        }
        log.info("[ROSTER RECHECK] open={} chuyen_khop={} chuyen_khong_khop={}", open.size(), nowMatch, nowMismatch);
    }

    private static String normalizeName(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D');   // NFD không tách được đ
        return n.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String cut(String s) {
        return s.length() <= NOTE_MAX ? s : s.substring(0, NOTE_MAX);
    }
}
