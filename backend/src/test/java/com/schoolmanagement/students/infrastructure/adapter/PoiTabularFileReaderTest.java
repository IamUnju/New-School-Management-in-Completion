package com.schoolmanagement.students.infrastructure.adapter;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoiTabularFileReaderTest {

    private final PoiTabularFileReader reader = new PoiTabularFileReader();

    @Test
    void readsCsvWithQuotesBomAndNormalisedHeaders() {
        String csv = "﻿First Name,Last Name,Guardian Phone,Notes\r\n"
                + "Neema,Mushi,0754123456,\"Likes \"\"maths\"\", art\"\r\n"
                + ",,,\r\n"
                + "Baraka,\"Mwakyusa\",,\n";
        List<Map<String, String>> rows = reader.read(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)),
                "students.csv", 10);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).containsEntry("first_name", "Neema").containsEntry("guardian_phone", "0754123456")
                .containsEntry("notes", "Likes \"maths\", art");
        assertThat(rows.get(1)).containsEntry("last_name", "Mwakyusa").doesNotContainKey("guardian_phone");
    }

    @Test
    void detectsSemicolonDelimitedCsv() {
        String csv = "first_name;last_name\nAsha;Juma\n";
        assertThat(reader.read(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "x.csv", 10))
                .containsExactly(Map.of("first_name", "Asha", "last_name", "Juma"));
    }

    @Test
    void readsExcelWithDateCells() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("first_name");
            header.createCell(1).setCellValue("date_of_birth");
            header.createCell(2).setCellValue("guardian_phone");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("Neema");
            var date = row.createCell(1);
            date.setCellValue(LocalDate.of(2015, 3, 14));
            var style = workbook.createCellStyle();
            style.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("dd/mm/yyyy"));
            date.setCellStyle(style);
            row.createCell(2).setCellValue(754123456d);
            workbook.write(out);
        }
        List<Map<String, String>> rows = reader.read(new ByteArrayInputStream(out.toByteArray()), "students.xlsx", 10);
        assertThat(rows).containsExactly(Map.of("first_name", "Neema", "date_of_birth", "2015-03-14",
                "guardian_phone", "754123456"));
    }

    @Test
    void rejectsUnknownFormatsAndTooManyRows() {
        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(new byte[0]), "x.pdf", 10))
                .isInstanceOf(BusinessRuleViolationException.class);
        String csv = "a\n1\n2\n3\n";
        assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "x.csv", 2))
                .hasMessageContaining("at most 2");
    }
}
