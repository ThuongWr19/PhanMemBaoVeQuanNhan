package vn.quankhu.baove.roster;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.roster.dto.RosterPreviewResponse;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RosterImportServiceTest {

    @Mock private RosterImportRepository importRepo;
    @Mock private RosterImportRowRepository rowRepo;
    @Mock private RosterEntryRepository entryRepo;
    @Mock private UnitRepository unitRepo;
    @Mock private OfficerUnitAccessService unitAccess;
    @Mock private JdbcTemplate jdbc;
    @Mock private AuditService auditService;
    @Mock private RosterMatchService rosterMatchService;

    @InjectMocks private RosterImportService service;

    @BeforeEach
    void setUp() {
        when(unitAccess.resolve(1L)).thenReturn(new OfficerUnitAccessService.UnitAccess(true, Set.of()));
        when(unitRepo.findByActiveTrueOrderByPathAsc()).thenReturn(List.of(unit(4L, "DD1"), unit(5L, "DD2")));
        when(importRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(entryRepo.findByActiveTrue()).thenReturn(List.of(
                entry("QN1", 4L), entry("QN2", 4L), entry("QN3", 5L)));
    }

    @Test
    @DisplayName("File của một đại đội không loại quân số đại đội khác")
    void fileOfOneUnitKeepsOtherUnits() throws Exception {
        RosterPreviewResponse r = service.upload(1L, excel(new String[][]{{"qn1", "DD1"}, {"QN9", "DD1"}}));

        assertThat(r.errorRows()).isZero();
        assertThat(r.newCount()).isEqualTo(1);      // QN9
        assertThat(r.removedCount()).isEqualTo(1);  // QN2 cùng DD1; QN3 ở DD2 không bị tính
    }

    @Test
    @DisplayName("Người chuyển đơn vị được tính là đổi đơn vị, không phải rời quân số")
    void movedSoldierIsNotRemoved() throws Exception {
        RosterPreviewResponse r = service.upload(1L,
                excel(new String[][]{{"QN1", "DD1"}, {"QN2", "DD2"}, {"QN3", "DD2"}}));

        assertThat(r.unitChangedCount()).isEqualTo(1);
        assertThat(r.removedCount()).isZero();
    }

    private static MockMultipartFile excel(String[][] rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet = wb.createSheet();
            var header = sheet.createRow(0);
            header.createCell(1).setCellValue("Số hiệu");
            header.createCell(2).setCellValue("Họ và tên");
            header.createCell(6).setCellValue("Mã đơn vị");
            for (int i = 0; i < rows.length; i++) {
                var row = sheet.createRow(i + 1);
                row.createCell(1).setCellValue(rows[i][0]);
                row.createCell(2).setCellValue("Quân nhân " + i);
                row.createCell(6).setCellValue(rows[i][1]);
            }
            wb.write(out);
            return new MockMultipartFile("file", "qs.xlsx", null, out.toByteArray());
        }
    }

    private static Unit unit(Long id, String code) {
        return new Unit() {
            @Override public Long getId() { return id; }
            @Override public String getCode() { return code; }
        };
    }

    private static RosterEntry entry(String number, Long unitId) {
        RosterEntry e = new RosterEntry();
        e.serviceNumber = number;
        e.unitId = unitId;
        return e;
    }
}
