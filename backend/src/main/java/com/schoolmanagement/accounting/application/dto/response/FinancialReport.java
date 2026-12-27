package com.schoolmanagement.accounting.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Every financial report has the same shape, so the screen, the PDF and the Excel export share one renderer: a title,
 * value columns (money or percent), sections of rows with an optional total row, and summary figures.
 *
 * @param code INCOME_STATEMENT, BALANCE_SHEET, TRIAL_BALANCE, CASH_FLOW, EXPENSES, BUDGET_VS_ACTUAL, REVENUE
 */
public record FinancialReport(String code, String title, String schoolName, String currency, LocalDate from, LocalDate to,
                              List<Column> columns, List<Section> sections, List<Figure> summary) {

    /** @param kind MONEY or PERCENT */
    public record Column(String label, String kind) {

        public static Column money(String label) {
            return new Column(label, "MONEY");
        }

        public static Column percent(String label) {
            return new Column(label, "PERCENT");
        }
    }

    /** @param values one per column (null = blank) */
    public record Row(String code, String label, List<BigDecimal> values) {
    }

    public record Section(String heading, List<Row> rows, Row total) {
    }

    public record Figure(String label, BigDecimal value) {
    }
}
