package vn.quankhu.baove.roster;

import org.apache.poi.ss.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.roster.dto.RosterImportSummary;
import vn.quankhu.baove.roster.dto.RosterPreviewResponse;
import vn.quankhu.baove.roster.dto.RosterRowDto;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class RosterImportService {

    private static final Logger log = LoggerFactory.getLogger(RosterImportService.class);
    private static final int MAX_ROWS = 5000;

    private final RosterImportRepository importRepo;
    private final RosterImportRowRepository rowRepo;
    private final RosterEntryRepository entryRepo;
    private final UnitRepository unitRepo;
    private final OfficerUnitAccessService unitAccess;
    private final JdbcTemplate jdbc;
    private final AuditService auditService;
    private final RosterMatchService rosterMatchService;

    public RosterImportService(RosterImportRepository importRepo,
                               RosterImportRowRepository rowRepo,
                               RosterEntryRepository entryRepo,
                               UnitRepository unitRepo,
                               OfficerUnitAccessService unitAccess,
                               JdbcTemplate jdbc,
                               AuditService auditService,
                               RosterMatchService rosterMatchService) {
        this.importRepo = importRepo;
        this.rowRepo = rowRepo;
        this.entryRepo = entryRepo;
        this.unitRepo = unitRepo;
        this.unitAccess = unitAccess;
        this.jdbc = jdbc;
        this.auditService = auditService;
        this.rosterMatchService = rosterMatchService;
    }

    // ============================ UPLOAD ============================

    @Transactional
    public RosterPreviewResponse upload(Long officerId, MultipartFile file) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File rỗng");
        }

        String original = file.getOriginalFilename();
        String fileName = (original == null || original.isBlank()) ? "roster.xlsx" : original;
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ nhận file .xlsx hoặc .xls");
        }

        Map<String, Long> unitByCode = new HashMap<>();
        for (Unit u : unitRepo.findByActiveTrueOrderByPathAsc()) {
            if (u.getCode() != null) {
                unitByCode.put(u.getCode().trim().toLowerCase(Locale.ROOT), u.getId());
            }
        }

        List<RosterImportRow> parsed = new ArrayList<>();
        Set<String> seenServiceNumbers = new HashSet<>();

        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            if (sheet == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File không có sheet nào");
            }

            DataFormatter fmt = new DataFormatter();
            int firstRow = sheet.getFirstRowNum();
            int lastRow = sheet.getLastRowNum();

            // Ánh xạ cột theo tiêu đề; nếu không nhận diện được thì dùng thứ tự mẫu 8.2
            Map<String, Integer> col = detectColumns(sheet.getRow(firstRow), fmt);

            int count = 0;
            for (int i = firstRow + 1; i <= lastRow; i++) {
                Row r = sheet.getRow(i);
                if (r == null) continue;

                String serviceNumber = cell(r, col.get("service"), fmt);
                String fullName      = cell(r, col.get("name"), fmt);
                String birthRaw      = cell(r, col.get("birth"), fmt);
                String rank          = cell(r, col.get("rank"), fmt);
                String position      = cell(r, col.get("position"), fmt);
                String unitCode      = cell(r, col.get("unit"), fmt);
                String phone         = cell(r, col.get("phone"), fmt);

                if (isBlank(serviceNumber) && isBlank(fullName) && isBlank(unitCode)) {
                    continue; // dòng trống
                }

                count++;
                if (count > MAX_ROWS) {
                    throw new ResponseStatusException(
                            HttpStatus.PAYLOAD_TOO_LARGE, "File vượt " + MAX_ROWS + " dòng");
                }

                RosterImportRow row = new RosterImportRow();
                row.rowNo = i + 1;
                row.serviceNumber = RosterMatchService.normalizeServiceNumber(serviceNumber);
                row.fullName = trim(fullName);
                row.birthDateRaw = trim(birthRaw);
                row.rank = trim(rank);
                row.position = trim(position);
                row.unitCode = trim(unitCode);
                row.phone = trim(phone);

                LocalDate birth = parseDate(birthRaw);
                row.birthDate = birth;

                Long unitId = null;
                if (!isBlank(unitCode)) {
                    unitId = unitByCode.get(unitCode.trim().toLowerCase(Locale.ROOT));
                }
                row.unitId = unitId;

                row.error = validate(row, birth, unitId, seenServiceNumbers, access);
                parsed.add(row);
            }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[ROSTER] Không đọc được Excel: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Không đọc được file Excel: " + e.getMessage());
        }

        if (parsed.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Không tìm thấy dòng dữ liệu nào (kiểm tra dòng tiêu đề)");
        }

        RosterImport imp = new RosterImport();
        imp.fileName = fileName;
        imp.importedBy = officerId;
        imp.status = "PENDING";
        imp.totalRecords = parsed.size();
        imp = importRepo.save(imp);

        int errors = 0;
        for (RosterImportRow row : parsed) {
            row.importId = imp.id;
            if (row.error != null) errors++;
        }
        rowRepo.saveAll(parsed);

        imp.errorCount = errors;
        importRepo.save(imp);

        Changes ch = computeChanges(parsed);
        imp.newCount = ch.newCount;
        imp.removedCount = ch.removedCount;
        imp.changedUnitCount = ch.unitChangedCount;
        importRepo.save(imp);

        log.info("[ROSTER UPLOAD] id={} rows={} errors={} by={}", imp.id, parsed.size(), errors, officerId);
        return toPreview(imp, parsed, ch);
    }

    // ============================ CONFIRM ============================

    @Transactional
    public RosterPreviewResponse confirm(Long officerId, Long importId) {
        unitAccess.resolve(officerId); // đảm bảo officer hợp lệ

        RosterImport imp = importRepo.findById(importId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import không tồn tại"));

        if (!"PENDING".equals(imp.status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Import đã được xử lý: " + imp.status);
        }

        List<RosterImportRow> rows = rowRepo.findByImportIdOrderByRowNoAsc(importId);
        long errors = rows.stream().filter(r -> r.error != null).count();
        if (errors > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Còn " + errors + " dòng lỗi, không thể xác nhận");
        }

        Changes ch = computeChanges(rows);

        // 1) Upsert từng dòng
        for (RosterImportRow r : rows) {
            jdbc.update("""
                    INSERT INTO roster_entries
                        (import_id, service_number, full_name, birth_date, rank, position,
                         unit_id, unit_code, phone, active, created_at, updated_at)
                    VALUES (?,?,?,?,?,?,?,?,?,TRUE, now(), now())
                    ON CONFLICT (service_number) DO UPDATE SET
                        import_id      = EXCLUDED.import_id,
                        full_name      = EXCLUDED.full_name,
                        birth_date     = EXCLUDED.birth_date,
                        rank           = EXCLUDED.rank,
                        position       = EXCLUDED.position,
                        unit_id        = EXCLUDED.unit_id,
                        unit_code      = EXCLUDED.unit_code,
                        phone          = EXCLUDED.phone,
                        active         = TRUE,
                        updated_at     = now()
                    """,
                    importId, r.serviceNumber, r.fullName,
                    r.birthDate == null ? null : java.sql.Date.valueOf(r.birthDate),
                    r.rank, r.position, r.unitId, r.unitCode, r.phone);
        }

        // 2) Đánh dấu người không còn trong file
        if (!ch.removedNumbers.isEmpty()) {
            String ph = String.join(",", Collections.nCopies(ch.removedNumbers.size(), "?"));
            jdbc.update("UPDATE roster_entries SET active = FALSE, updated_at = now() "
                    + "WHERE active = TRUE AND service_number IN (" + ph + ")", ch.removedNumbers.toArray());
        }

        // 3) Ghi biến động + đồng bộ đơn vị cho người đã đăng ký
        for (RosterImportRow r : rows) {
            Long oldUnit = ch.oldUnitByNumber.get(r.serviceNumber);
            if (oldUnit == null) {
                insertChange(importId, r.serviceNumber, "NEW", null, r.unitId);
            } else if (!Objects.equals(oldUnit, r.unitId)) {
                insertChange(importId, r.serviceNumber, "UNIT_CHANGED", oldUnit, r.unitId);
                jdbc.update("UPDATE soldiers SET unit_id = ?, updated_at = now() WHERE service_number = ?",
                        r.unitId, r.serviceNumber);
            }
        }
        for (String removed : ch.removedNumbers) {
            insertChange(importId, removed, "REMOVED", ch.oldUnitByNumber.get(removed), null);
        }

        // 4) Hồ sơ đang chờ được đối chiếu lại theo quân số mới
        rosterMatchService.recheckOpenRegistrations();

        imp.status = "CONFIRMED";
        imp.newCount = ch.newCount;
        imp.removedCount = ch.removedCount;
        imp.changedUnitCount = ch.unitChangedCount;
        importRepo.save(imp);

        log.info("[ROSTER CONFIRM] id={} new={} removed={} unitChanged={} by={}",
                importId, ch.newCount, ch.removedCount, ch.unitChangedCount, officerId);
                
        auditService.log(officerId, "ROSTER_CONFIRM", "roster_import", importId, null);
        return toPreview(imp, rows, ch);
    }

    // ============================ QUERY ============================

    public RosterPreviewResponse detail(Long officerId, Long importId) {
        unitAccess.resolve(officerId);
        RosterImport imp = importRepo.findById(importId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import không tồn tại"));
        List<RosterImportRow> rows = rowRepo.findByImportIdOrderByRowNoAsc(importId);
        return toPreview(imp, rows, computeChanges(rows));
    }

    public List<RosterImportSummary> list(Long officerId) {
        unitAccess.resolve(officerId);
        return importRepo.findTop50ByOrderByIdDesc().stream()
                .map(i -> new RosterImportSummary(
                        i.id, i.fileName, i.status, i.totalRecords, i.errorCount,
                        i.newCount, i.removedCount, i.changedUnitCount, i.importedAt))
                .toList();
    }

    // ============================ HELPERS ============================

    private static class Changes {
        int newCount = 0;
        int removedCount = 0;
        int unitChangedCount = 0;
        Map<String, Long> oldUnitByNumber = new HashMap<>();
        List<String> removedNumbers = new ArrayList<>();
    }

    private Changes computeChanges(List<RosterImportRow> rows) {
        Changes ch = new Changes();

        Map<String, Long> current = new HashMap<>();
        for (RosterEntry e : entryRepo.findByActiveTrue()) {
            current.put(e.serviceNumber, e.unitId);
        }
        ch.oldUnitByNumber.putAll(current);

        Set<String> inFile = new HashSet<>();
        Set<Long> unitsInFile = new HashSet<>();
        for (RosterImportRow r : rows) {
            if (r.error != null || r.serviceNumber == null) continue;
            inFile.add(r.serviceNumber);
            unitsInFile.add(r.unitId);

            if (!current.containsKey(r.serviceNumber)) {
                ch.newCount++;
            } else if (!Objects.equals(current.get(r.serviceNumber), r.unitId)) {
                ch.unitChangedCount++;
            }
        }

        // Chỉ coi là rời quân số khi đơn vị của người đó có mặt trong file:
        // file của một đại đội không nói gì về quân số đại đội khác.
        for (Map.Entry<String, Long> e : current.entrySet()) {
            if (!inFile.contains(e.getKey()) && unitsInFile.contains(e.getValue())) {
                ch.removedCount++;
                ch.removedNumbers.add(e.getKey());
            }
        }
        return ch;
    }

    private void insertChange(Long importId, String number, String type, Long oldUnit, Long newUnit) {
        Long soldierId = null;
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM soldiers WHERE service_number = ?", Long.class, number);
        if (!ids.isEmpty()) soldierId = ids.get(0);

        jdbc.update("""
                INSERT INTO roster_changes
                    (import_id, soldier_id, service_number, change_type, old_unit_id, new_unit_id, created_at)
                VALUES (?,?,?,?::roster_change_type,?,?, now())
                """,
                importId, soldierId, number, type, oldUnit, newUnit);
    }

    private RosterPreviewResponse toPreview(RosterImport imp, List<RosterImportRow> rows, Changes ch) {
        List<RosterRowDto> dtos = rows.stream()
                .map(r -> new RosterRowDto(
                        r.rowNo, r.serviceNumber, r.fullName,
                        r.birthDate != null ? r.birthDate.toString() : r.birthDateRaw,
                        r.rank, r.position, r.unitCode, r.phone, r.error))
                .toList();

        int errors = (int) rows.stream().filter(r -> r.error != null).count();

        return new RosterPreviewResponse(
                imp.id, imp.fileName, imp.status, rows.size(), errors,
                ch.newCount, ch.removedCount, ch.unitChangedCount, dtos);
    }

    private String validate(RosterImportRow row,
                            LocalDate birth,
                            Long unitId,
                            Set<String> seen,
                            OfficerUnitAccessService.UnitAccess access) {

        if (isBlank(row.serviceNumber)) return "Thiếu số hiệu quân nhân";
        if (isBlank(row.fullName))      return "Thiếu họ và tên";
        if (isBlank(row.unitCode))      return "Thiếu mã đơn vị";
        if (unitId == null)             return "Mã đơn vị không có trong cây đơn vị: " + row.unitCode;

        if (!access.allAccess() && !access.allowedUnitIds().contains(unitId)) {
            return "Không có quyền nhập quân số cho đơn vị: " + row.unitCode;
        }
        if (!isBlank(row.birthDateRaw) && birth == null) {
            return "Ngày sinh không hợp lệ (dd/MM/yyyy): " + row.birthDateRaw;
        }
        if (!seen.add(row.serviceNumber)) {
            return "Số hiệu bị trùng trong file: " + row.serviceNumber;
        }
        return null;
    }

    private Map<String, Integer> detectColumns(Row header, DataFormatter fmt) {
        Map<String, Integer> map = new HashMap<>();
        // mặc định theo mẫu 8.2
        map.put("service", 1);
        map.put("name", 2);
        map.put("birth", 3);
        map.put("rank", 4);
        map.put("position", 5);
        map.put("unit", 6);
        map.put("phone", 7);

        if (header == null) return map;

        for (int i = header.getFirstCellNum(); i < header.getLastCellNum(); i++) {
            String h = normalize(cell(header, i, fmt));
            if (h.isEmpty()) continue;

            if (h.contains("so hieu") || h.contains("quan nhan")) map.put("service", i);
            else if (h.contains("ho va ten") || h.equals("ho ten") || h.contains("ho ten")) map.put("name", i);
            else if (h.contains("ngay sinh")) map.put("birth", i);
            else if (h.contains("cap bac")) map.put("rank", i);
            else if (h.contains("chuc vu")) map.put("position", i);
            else if (h.contains("ma don vi") || h.contains("don vi")) map.put("unit", i);
            else if (h.contains("dien thoai")) map.put("phone", i);
        }
        return map;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D');
        return n.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static String cell(Row r, Integer idx, DataFormatter fmt) {
        if (r == null || idx == null || idx < 0) return null;
        Cell c = r.getCell(idx);
        if (c == null) return null;

        if (c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
            return DateTimeFormatter.ofPattern("dd/MM/yyyy")
                    .format(c.getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
        }
        String v = fmt.formatCellValue(c);
        return v == null ? null : v.trim();
    }

    private static LocalDate parseDate(String raw) {
        if (isBlank(raw)) return null;
        String s = raw.trim();
        String[] patterns = {"dd/MM/yyyy", "d/M/yyyy", "yyyy-MM-dd", "dd-MM-yyyy"};
        for (String p : patterns) {
            try {
                return LocalDate.parse(s, DateTimeFormatter.ofPattern(p));
            } catch (Exception ignored) { }
        }
        return null;
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }
    private static String trim(String s) { return s == null ? null : s.trim(); }
}