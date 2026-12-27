package com.schoolmanagement.students.application.port;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

/** Reads the first sheet of an Excel workbook or a CSV file into rows keyed by normalised header. */
public interface TabularFileReader {

    /**
     * @param filename used to detect the format (.xlsx, .xls or .csv)
     * @return data rows in file order; keys are headers in lower snake case ("Guardian Phone" → "guardian_phone"),
     * values are trimmed strings (dates as yyyy-MM-dd), blank cells absent
     */
    List<Map<String, String>> read(InputStream content, String filename, int maxRows);
}
