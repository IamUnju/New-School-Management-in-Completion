package com.schoolmanagement.shared.storage;

/** Logical storage folders. The folder name is the second segment of every object key. */
public enum StorageCategory {
    STUDENT_PHOTOS("student-photos"),
    STUDENT_DOCUMENTS("student-documents"),
    EMPLOYEE_DOCUMENTS("employee-documents"),
    ASSIGNMENT_ATTACHMENTS("assignment-attachments"),
    ASSIGNMENT_SUBMISSIONS("assignment-submissions"),
    REPORT_CARDS("report-cards"),
    RECEIPTS("receipts"),
    PAYSLIPS("payslips"),
    TIMETABLES("timetables"),
    SCHOOL_BRANDING("school-branding"),
    IMPORTS("imports"),
    EXPORTS("exports");

    private final String folder;

    StorageCategory(String folder) {
        this.folder = folder;
    }

    public String folder() {
        return folder;
    }
}
