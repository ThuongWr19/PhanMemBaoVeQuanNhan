package vn.quankhu.baove.report;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Component
public class PdfReportExporter {
    private static final Logger log = LoggerFactory.getLogger(PdfReportExporter.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public byte[] exportQuarterlyReport(Map<String, Object> report) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 54, 36);
        PdfWriter.getInstance(doc, out);
        doc.open();

        // Font UTF-8
        BaseFont bf = BaseFont.createFont("Helvetica", BaseFont.WINANSI, BaseFont.EMBEDDED);
        Font titleFont = new Font(bf, 16, Font.BOLD);
        Font headerFont = new Font(bf, 10, Font.BOLD);
        Font normalFont = new Font(bf, 10, Font.NORMAL);

        // Title
        Paragraph title = new Paragraph(
                "BÁO CÁO QUÝ " + report.get("quarter") + "/" + report.get("year"),
                titleFont
        );
        title.setAlignment(Element.ALIGN_CENTER);
        doc.add(title);
        doc.add(new Paragraph("\n"));

        // Period
        Paragraph period = new Paragraph(
                "Kỳ báo cáo: " + formatInstant(report.get("periodStart").toString()) +
                        " - " + formatInstant(report.get("periodEnd").toString()),
                normalFont
        );
        doc.add(period);
        doc.add(new Paragraph("\n"));

        // Table
        Table table = new Table(8);
        table.setWidths(new int[]{25, 12, 12, 12, 12, 12, 12, 12});
        table.setWidth(100);
        table.setBorderWidth(1);
        table.setBorderColor(Color.BLACK);
        table.setPadding(4);

        // Header
        String[] headers = {"Đơn vị", "Quân nhân", "Thiết bị", "Tỷ lệ cài", "Sự kiện", "Đỏ", "Vàng", "Đã xử lý"};
        for (String h : headers) {
            Cell cell = new Cell(new Paragraph(h, headerFont));
            cell.setBackgroundColor(Color.LIGHT_GRAY);
            table.addCell(cell);
        }

        // Data
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> units = (List<Map<String, Object>>) report.get("units");
        for (Map<String, Object> unit : units) {
            table.addCell(new Paragraph(unit.get("unitName").toString(), normalFont));
            table.addCell(new Paragraph(toLong(unit.get("soldierCount")) + "", normalFont));
            table.addCell(new Paragraph(toLong(unit.get("deviceCount")) + "", normalFont));
            table.addCell(new Paragraph(toLong(unit.get("installRate")) + "%", normalFont));
            table.addCell(new Paragraph(toLong(unit.get("eventCount")) + "", normalFont));
            table.addCell(new Paragraph(toLong(unit.get("redAlertCount")) + "", normalFont));
            table.addCell(new Paragraph(toLong(unit.get("yellowAlertCount")) + "", normalFont));
            table.addCell(new Paragraph(toLong(unit.get("resolvedCount")) + "", normalFont));
        }

        doc.add(table);
        doc.close();
        return out.toByteArray();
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