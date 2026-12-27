package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.response.ResultResponses;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.pdf.HtmlPdfRenderer;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Report card PDFs (one student, or a whole class in one file) and the class broadsheet in Excel. */
@Service
public class ResultDocumentsUseCase {

    public record Document(String filename, String contentType, byte[] content) {
    }

    private final ResultsUseCase results;
    private final HtmlPdfRenderer pdf;
    private final CoreApi core;

    public ResultDocumentsUseCase(ResultsUseCase results, HtmlPdfRenderer pdf, CoreApi core) {
        this.results = results;
        this.pdf = pdf;
        this.core = core;
    }

    @Transactional(readOnly = true)
    public Document reportCardPdf(UUID reportCardId) {
        ResultResponses.ReportCardResponse card = results.reportCard(reportCardId);
        return new Document("report-card-" + safe(card.admissionNumber()) + ".pdf", "application/pdf", render(List.of(card)));
    }

    /**
     * Portal download: the report card must belong to the student and be published (parents and students never see
     * results before publication). Anything else is reported as not found.
     */
    @Transactional(readOnly = true)
    public Document publishedReportCardPdf(UUID studentId, UUID reportCardId) {
        ResultResponses.ReportCardResponse card = results.publishedOfStudent(studentId).stream()
                .filter(c -> c.id().equals(reportCardId)).findFirst()
                .orElseThrow(() -> new com.schoolmanagement.shared.domain.ResourceNotFoundException("Report card", reportCardId));
        return new Document("report-card-" + safe(card.admissionNumber()) + "-" + safe(card.examinationName()) + ".pdf",
                "application/pdf", render(List.of(card)));
    }

    @Transactional(readOnly = true)
    public Document classReportCardsPdf(UUID examinationId, UUID classId) {
        List<ResultResponses.ReportCardResponse> cards = results.reportCardsOfClass(examinationId, classId);
        if (cards.isEmpty()) {
            throw new BusinessRuleViolationException("NO_RESULTS", "This class has no computed results.");
        }
        return new Document("report-cards-" + safe(cards.getFirst().className()) + ".pdf", "application/pdf", render(cards));
    }

    @Transactional(readOnly = true)
    public Document broadsheetExcel(UUID examinationId, UUID classId) {
        ResultResponses.Broadsheet sheet = results.broadsheet(examinationId, classId);
        boolean percentage = "PERCENTAGE".equals(sheet.gradingType());
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = book.createSheet("Broadsheet");
            CellStyle bold = book.createCellStyle();
            Font font = book.createFont();
            font.setBold(true);
            bold.setFont(font);
            Row title = s.createRow(0);
            title.createCell(0).setCellValue(schoolName() + " — " + sheet.examinationName() + " — " + sheet.className());
            title.getCell(0).setCellStyle(bold);
            Row header = s.createRow(2);
            int col = 0;
            for (String h : List.of("Position", "Admission no.", "Student")) {
                header.createCell(col++).setCellValue(h);
            }
            for (ResultResponses.SubjectColumn subject : sheet.subjects()) {
                header.createCell(col++).setCellValue(subject.code() + (percentage ? " %" : ""));
                if (percentage) {
                    header.createCell(col++).setCellValue(subject.code() + " grade");
                }
            }
            for (String h : percentage ? List.of("Average", "Grade", "Points", "Division", "Grade position") : List.of("Grade")) {
                header.createCell(col++).setCellValue(h);
            }
            header.forEach(c -> c.setCellStyle(bold));
            int r = 3;
            for (ResultResponses.BroadsheetRow row : sheet.rows()) {
                Row line = s.createRow(r++);
                int c = 0;
                setNumber(line, c++, row.position());
                line.createCell(c++).setCellValue(nullToEmpty(row.admissionNumber()));
                line.createCell(c++).setCellValue(nullToEmpty(row.studentName()));
                for (ResultResponses.SubjectColumn subject : sheet.subjects()) {
                    ResultResponses.Cell cell = row.cells().get(subject.subjectId());
                    if (percentage) {
                        setNumber(line, c++, cell == null ? null : cell.percentage());
                    }
                    line.createCell(c++).setCellValue(cell == null || cell.grade() == null ? "" : cell.grade());
                }
                if (percentage) {
                    setNumber(line, c++, row.average());
                    line.createCell(c++).setCellValue(nullToEmpty(row.grade()));
                    setNumber(line, c++, row.totalPoints());
                    line.createCell(c++).setCellValue(nullToEmpty(row.division()));
                    setNumber(line, c++, row.gradeLevelPosition());
                } else {
                    line.createCell(c++).setCellValue(nullToEmpty(row.grade()));
                }
            }
            r++;
            Row summary = s.createRow(r++);
            summary.createCell(0).setCellValue("Class average");
            setNumber(summary, 2, sheet.classAverage());
            for (Map.Entry<String, Long> e : sheet.gradeCounts().entrySet()) {
                Row line = s.createRow(r++);
                line.createCell(0).setCellValue("Grade " + e.getKey());
                line.createCell(2).setCellValue(e.getValue());
            }
            for (Map.Entry<String, Long> e : sheet.divisionCounts().entrySet()) {
                Row line = s.createRow(r++);
                line.createCell(0).setCellValue("Division " + e.getKey());
                line.createCell(2).setCellValue(e.getValue());
            }
            // fixed widths: autoSizeColumn needs font metrics, which slim server images may not have
            for (int i = 0; i < col; i++) {
                s.setColumnWidth(i, (i == 2 ? 28 : i == 1 ? 18 : 11) * 256);
            }
            s.createFreezePane(3, 3);
            book.write(out);
            return new Document("broadsheet-" + safe(sheet.className()) + ".xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private byte[] render(List<ResultResponses.ReportCardResponse> cards) {
        return pdf.render("report-card", Map.of("cards", cards, "schoolName", schoolName(),
                "title", cards.size() == 1 ? "Report card " + nullToEmpty(cards.getFirst().studentName()) : "Report cards"));
    }

    private String schoolName() {
        return core.findSchool(TenantContext.requireSchoolId()).map(CoreApi.SchoolSummary::name).orElse("");
    }

    private static void setNumber(Row row, int col, Object value) {
        if (value instanceof BigDecimal d) {
            row.createCell(col).setCellValue(d.doubleValue());
        } else if (value instanceof Integer i) {
            row.createCell(col).setCellValue(i);
        } else {
            row.createCell(col).setCellValue("");
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String safe(String value) {
        return value == null ? "class" : value.replaceAll("[^A-Za-z0-9._-]+", "-");
    }
}
