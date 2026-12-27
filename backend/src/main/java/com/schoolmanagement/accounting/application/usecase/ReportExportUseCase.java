package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.response.FinancialReport;
import com.schoolmanagement.shared.pdf.HtmlPdfRenderer;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Exports any {@link FinancialReport} to PDF (Thymeleaf + OpenHTMLtoPDF) or Excel (Apache POI). */
@Service
public class ReportExportUseCase {

    public record Document(String filename, String contentType, byte[] content) {
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final HtmlPdfRenderer pdf;
    private final Clock clock;

    public ReportExportUseCase(HtmlPdfRenderer pdf, Clock clock) {
        this.pdf = pdf;
        this.clock = clock;
    }

    public Document pdf(FinancialReport report) {
        Map<String, Object> model = new HashMap<>();
        model.put("r", report);
        model.put("period", period(report));
        model.put("wide", report.columns().size() > 4);
        List<Map<String, Object>> sections = new ArrayList<>();
        for (FinancialReport.Section s : report.sections()) {
            Map<String, Object> section = new HashMap<>();
            section.put("heading", s.heading());
            section.put("rows", s.rows().stream().map(r -> formatRow(report, r)).toList());
            section.put("total", s.total() == null ? null : formatRow(report, s.total()));
            sections.add(section);
        }
        model.put("sections", sections);
        model.put("summary", report.summary().stream().map(f -> Map.of("label", f.label(),
                "value", f.label().endsWith("(%)") ? percent(f.value()) : money(f.value()))).toList());
        return new Document(filename(report, "pdf"), "application/pdf", pdf.render("financial-report", model));
    }

    public Document excel(FinancialReport report) {
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet(report.title().length() > 30 ? report.title().substring(0, 30) : report.title());
            Font boldFont = book.createFont();
            boldFont.setBold(true);
            CellStyle bold = book.createCellStyle();
            bold.setFont(boldFont);
            CellStyle moneyStyle = book.createCellStyle();
            moneyStyle.setDataFormat(book.createDataFormat().getFormat("#,##0.00"));
            CellStyle moneyBold = book.createCellStyle();
            moneyBold.cloneStyleFrom(moneyStyle);
            moneyBold.setFont(boldFont);
            CellStyle pct = book.createCellStyle();
            pct.setDataFormat(book.createDataFormat().getFormat("0.0"));
            int r = 0;
            text(sheet.createRow(r++), 0, report.schoolName(), bold);
            text(sheet.createRow(r++), 0, report.title(), bold);
            text(sheet.createRow(r++), 0, period(report) + " · " + report.currency(), null);
            r++;
            Row header = sheet.createRow(r++);
            text(header, 0, "", bold);
            for (int c = 0; c < report.columns().size(); c++) {
                text(header, c + 1, report.columns().get(c).label(), bold);
            }
            for (FinancialReport.Section s : report.sections()) {
                text(sheet.createRow(r++), 0, s.heading(), bold);
                for (FinancialReport.Row row : s.rows()) {
                    write(sheet.createRow(r++), report, row, null, moneyStyle, pct);
                }
                if (s.total() != null) {
                    write(sheet.createRow(r++), report, s.total(), bold, moneyBold, pct);
                }
                r++;
            }
            for (FinancialReport.Figure f : report.summary()) {
                Row row = sheet.createRow(r++);
                text(row, 0, f.label(), bold);
                if (f.value() != null) {
                    Cell cell = row.createCell(1);
                    cell.setCellValue(f.value().doubleValue());
                    cell.setCellStyle(f.label().endsWith("(%)") ? pct : moneyBold);
                }
            }
            sheet.setColumnWidth(0, 60 * 256);
            for (int c = 1; c <= report.columns().size(); c++) {
                sheet.setColumnWidth(c, 18 * 256);
            }
            book.write(out);
            return new Document(filename(report, "xlsx"),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Row row, FinancialReport report, FinancialReport.Row data, CellStyle labelStyle, CellStyle money, CellStyle pct) {
        text(row, 0, data.label(), labelStyle);
        for (int c = 0; c < data.values().size() && c < report.columns().size(); c++) {
            BigDecimal v = data.values().get(c);
            if (v == null) {
                continue;
            }
            Cell cell = row.createCell(c + 1);
            cell.setCellValue(v.doubleValue());
            cell.setCellStyle("PERCENT".equals(report.columns().get(c).kind()) ? pct : money);
        }
    }

    private static void text(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value == null ? "" : value);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    private static Map<String, Object> formatRow(FinancialReport report, FinancialReport.Row row) {
        List<String> values = new ArrayList<>();
        for (int c = 0; c < report.columns().size(); c++) {
            BigDecimal v = c < row.values().size() ? row.values().get(c) : null;
            values.add("PERCENT".equals(report.columns().get(c).kind()) ? percent(v) : money(v));
        }
        return Map.of("label", row.label(), "values", values);
    }

    static String money(BigDecimal value) {
        if (value == null) {
            return "";
        }
        String text = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value.abs());
        return value.signum() < 0 ? "(" + text + ")" : text;
    }

    static String percent(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString() + "%";
    }

    static String period(FinancialReport report) {
        if (report.from() == null) {
            return "As at " + DATE.format(report.to());
        }
        return DATE.format(report.from()) + " – " + DATE.format(report.to());
    }

    private String filename(FinancialReport report, String extension) {
        LocalDate to = report.to() == null ? LocalDate.now(clock) : report.to();
        return report.code().toLowerCase().replace('_', '-') + "-" + to + "." + extension;
    }
}
