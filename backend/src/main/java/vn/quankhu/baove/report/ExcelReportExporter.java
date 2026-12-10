package vn.quankhu.baove.report;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Component
public class ExcelReportExporter {
    private static final Logger log = LoggerFactory.getLogger(ExcelReportExporter.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public byte[] exportQuarterlyReport(Map<String, Object> report) throws IOException {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Báo cáo quý");

            // Header style
            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setFontHeightInPoints((short) 12);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Title
            Row titleRow = sheet.createRow(0);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("BÁO CÁO QUÝ " + report.get("quarter") + "/" + report.get("year"));
            titleCell.setCellStyle(headerStyle);
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 5));

            // Period
            Row periodRow = sheet.createRow(1);
            periodRow.createCell(0).setCellValue("Kỳ báo cáo:");
            periodRow.createCell(1).setCellValue(
                    formatInstant(report.get("periodStart").toString()) + " - " + formatInstant(report.get("periodEnd").toString())
            );

            // Unit headers
            Row headerRow = sheet.createRow(3);
            String[] headers = {"Đơn vị", "Quân nhân", "Thiết bị", "Tỷ lệ cài", "Sự kiện", "Cảnh báo đỏ", "Cảnh báo vàng", "Đã xử lý"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Data rows
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> units = (List<Map<String, Object>>) report.get("units");
            int rowNum = 4;
            for (Map<String, Object> unit : units) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(unit.get("unitName").toString());
                row.createCell(1).setCellValue(toLong(unit.get("soldierCount")));
                row.createCell(2).setCellValue(toLong(unit.get("deviceCount")));
                row.createCell(3).setCellValue(toLong(unit.get("installRate")) + "%");
                row.createCell(4).setCellValue(toLong(unit.get("eventCount")));
                row.createCell(5).setCellValue(toLong(unit.get("redAlertCount")));
                row.createCell(6).setCellValue(toLong(unit.get("yellowAlertCount")));
                row.createCell(7).setCellValue(toLong(unit.get("resolvedCount")));
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        }
    }

    private String formatInstant(String iso) {
        try {
            Instant instant = Instant.parse(iso);
            return instant.atZone(ZONE).format(FMT);
        } catch (Exception e) {
            return iso;
        }
    }

    private long toLong(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).longValue();
        try {
            return Long.parseLong(v.toString());
        } catch (Exception e) {
            return 0;
        }
    }
}