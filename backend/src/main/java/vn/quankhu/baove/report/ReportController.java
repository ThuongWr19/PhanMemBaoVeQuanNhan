package vn.quankhu.baove.report;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.report.dto.WeekendSummaryDto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cb2/reports")
public class ReportController {
    private static final Logger log = LoggerFactory.getLogger(ReportController.class);
    private final ReportService service;
    private final ExcelReportExporter excelExporter;
    private final PdfReportExporter pdfExporter;

    public ReportController(ReportService service,
                            ExcelReportExporter excelExporter,
                            PdfReportExporter pdfExporter) {
        this.service = service;
        this.excelExporter = excelExporter;
        this.pdfExporter = pdfExporter;
    }

    @GetMapping("/weekend")
    public List<WeekendSummaryDto> weekendSummaries(
            Authentication auth,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return service.getWeekendSummaries(Long.parseLong(auth.getName()), unitId, from, to);
    }

    @GetMapping("/quarter")
    public Map<String, Object> quarterlyReport(
            Authentication auth,
            @RequestParam(required = false) Long unitId,
            @RequestParam int year,
            @RequestParam int quarter
    ) {
        if (quarter < 1 || quarter > 4) {
            throw new IllegalArgumentException("Quarter phải từ 1 đến 4");
        }
        return service.generateQuarterlyReport(Long.parseLong(auth.getName()), unitId, year, quarter);
    }

    @GetMapping("/quarter/export")
    public ResponseEntity<byte[]> exportQuarterlyReport(
            Authentication auth,
            @RequestParam(required = false) Long unitId,
            @RequestParam int year,
            @RequestParam int quarter,
            @RequestParam(defaultValue = "xlsx") String format
    ) {
        Map<String, Object> report = service.generateQuarterlyReport(
                Long.parseLong(auth.getName()), unitId, year, quarter
        );

        try {
            byte[] content;
            String contentType;
            String filename;

            if ("pdf".equalsIgnoreCase(format)) {
                content = pdfExporter.exportQuarterlyReport(report);
                contentType = "application/pdf";
                filename = String.format("bao_cao_quy_%d_%d.pdf", quarter, year);
            } else {
                content = excelExporter.exportQuarterlyReport(report);
                contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
                filename = String.format("bao_cao_quy_%d_%d.xlsx", quarter, year);
            }

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(content);
        } catch (Exception e) {
            log.error("[REPORT] Export failed: {}", e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Xuất báo cáo thất bại");
        }
    }
}