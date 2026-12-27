package com.schoolmanagement.students.application.dto.response;

import java.util.List;

/**
 * Validation report of a bulk import. Nothing is saved unless the file has no errors and
 * {@code committed} is true (all-or-nothing).
 */
public record ImportReportResponse(int totalRows, int validRows, boolean committed, int studentsCreated,
                                   int guardiansCreated, int guardiansReused, List<RowError> errors) {

    /** {@code row} is the spreadsheet row number (header = row 1). */
    public record RowError(int row, String column, String message) {
    }
}
