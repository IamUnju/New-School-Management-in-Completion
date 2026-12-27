package com.schoolmanagement.students.infrastructure.adapter;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.students.application.port.TabularFileReader;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Excel (.xlsx/.xls, Apache POI) and CSV (RFC 4180: quotes, commas or semicolons) reader. */
@Component
class PoiTabularFileReader implements TabularFileReader {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;

    @Override
    public List<Map<String, String>> read(InputStream content, String filename, int maxRows) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
                return readWorkbook(content, maxRows);
            }
            if (name.endsWith(".csv") || name.endsWith(".txt")) {
                return readCsv(content, maxRows);
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof BusinessRuleViolationException rule) {
                throw rule;
            }
            throw new BusinessRuleViolationException("IMPORT_UNREADABLE", "The file could not be read: " + e.getMessage());
        }
        throw new BusinessRuleViolationException("IMPORT_FORMAT", "Upload an Excel (.xlsx) or CSV (.csv) file.");
    }

    private List<Map<String, String>> readWorkbook(InputStream content, int maxRows) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(content)) {
            if (workbook.getNumberOfSheets() == 0) {
                return List.of();
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            List<String> headers = null;
            List<Map<String, String>> rows = new ArrayList<>();
            for (Row row : sheet) {
                List<String> cells = new ArrayList<>();
                int last = Math.max(row.getLastCellNum(), 0);
                for (int i = 0; i < last; i++) {
                    cells.add(cellText(row.getCell(i), formatter));
                }
                if (cells.stream().allMatch(String::isBlank)) {
                    continue;
                }
                if (headers == null) {
                    headers = cells.stream().map(PoiTabularFileReader::normalizeHeader).toList();
                    continue;
                }
                addRow(rows, headers, cells, maxRows);
            }
            return rows;
        }
    }

    private static String cellText(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        if (type == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate().format(ISO);
        }
        return formatter.formatCellValue(cell).trim();
    }

    private List<Map<String, String>> readCsv(InputStream content, int maxRows) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(content, StandardCharsets.UTF_8));
        StringBuilder all = new StringBuilder();
        char[] buffer = new char[8192];
        int read;
        while ((read = reader.read(buffer)) != -1) {
            all.append(buffer, 0, read);
        }
        String text = all.toString();
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        int firstLineEnd = text.indexOf('\n');
        String firstLine = firstLineEnd < 0 ? text : text.substring(0, firstLineEnd);
        char delimiter = count(firstLine, ';') > count(firstLine, ',') ? ';' : ',';
        List<List<String>> records = parseCsv(text, delimiter);
        List<String> headers = null;
        List<Map<String, String>> rows = new ArrayList<>();
        for (List<String> record : records) {
            if (record.stream().allMatch(String::isBlank)) {
                continue;
            }
            if (headers == null) {
                headers = record.stream().map(PoiTabularFileReader::normalizeHeader).toList();
                continue;
            }
            addRow(rows, headers, record, maxRows);
        }
        return rows;
    }

    static List<List<String>> parseCsv(String text, char delimiter) {
        List<List<String>> records = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == delimiter) {
                current.add(field.toString().trim());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                current.add(field.toString().trim());
                field.setLength(0);
                records.add(current);
                current = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        if (field.length() > 0 || !current.isEmpty()) {
            current.add(field.toString().trim());
            records.add(current);
        }
        return records;
    }

    private static void addRow(List<Map<String, String>> rows, List<String> headers, List<String> cells, int maxRows) {
        if (rows.size() >= maxRows) {
            throw new BusinessRuleViolationException("IMPORT_TOO_LARGE", "A file can contain at most " + maxRows + " rows.");
        }
        Map<String, String> row = new LinkedHashMap<>();
        for (int i = 0; i < headers.size() && i < cells.size(); i++) {
            String value = cells.get(i) == null ? "" : cells.get(i).trim();
            if (!headers.get(i).isEmpty() && !value.isEmpty()) {
                row.put(headers.get(i), value);
            }
        }
        rows.add(row);
    }

    static String normalizeHeader(String header) {
        return header == null ? "" : header.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    private static int count(String text, char c) {
        int n = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }
}
