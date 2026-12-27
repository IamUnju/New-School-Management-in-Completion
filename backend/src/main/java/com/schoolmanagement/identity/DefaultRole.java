package com.schoolmanagement.identity;

import java.util.Set;

/**
 * Roles created for every new school. After onboarding, a school may edit their permissions,
 * rename them or add roles of its own: authorization always uses permission codes, never these names.
 */
public enum DefaultRole {

    SCHOOL_ADMINISTRATOR("School Administrator", "Full control of the school", true, Set.of()),
    HEAD_TEACHER("Head Teacher", "Academic leadership, approvals and oversight", false, Set.of(
            "DASHBOARD_VIEW", "PORTAL_TEACHER_ACCESS", "CORE_SCHOOL_VIEW", "CORE_ACADEMIC_STRUCTURE_VIEW",
            "CORE_ACADEMIC_STRUCTURE_MANAGE", "IDENTITY_USER_VIEW", "STUDENT_VIEW", "STUDENT_MANAGE", "STUDENT_ADMIT",
            "STUDENT_TRANSFER", "STUDENT_PROMOTE", "STUDENT_ATTENDANCE_TAKE", "STUDENT_ATTENDANCE_VIEW",
            "STUDENT_DISCIPLINE_MANAGE", "STUDENT_MEDICAL_VIEW", "ACADEMICS_VIEW", "ACADEMICS_MANAGE", "TIMETABLE_VIEW",
            "TIMETABLE_MANAGE", "TIMETABLE_PUBLISH", "EXAMINATION_VIEW", "EXAMINATION_MANAGE", "EXAMINATION_MARKS_ENTER",
            "EXAMINATION_RESULTS_APPROVE", "EXAMINATION_RESULTS_PUBLISH", "EXAMINATION_CLEARANCE_MANAGE",
            "EXAMINATION_NUMBER_OVERRIDE", "FINANCE_VIEW", "FINANCE_PAYMENT_VIEW", "HR_EMPLOYEE_VIEW", "HR_LEAVE_APPROVE",
            "EVENTS_VIEW", "EVENTS_MANAGE", "COMMUNICATIONS_SEND", "REPORTING_VIEW", "AUDIT_VIEW")),
    ACADEMIC_OFFICER("Academic Officer", "Academic structure, curriculum, timetable and examinations", false, Set.of(
            "DASHBOARD_VIEW", "CORE_SCHOOL_VIEW", "CORE_ACADEMIC_STRUCTURE_VIEW", "CORE_ACADEMIC_STRUCTURE_MANAGE",
            "STUDENT_VIEW", "STUDENT_ATTENDANCE_VIEW", "ACADEMICS_VIEW", "ACADEMICS_MANAGE", "TIMETABLE_VIEW",
            "TIMETABLE_MANAGE", "EXAMINATION_VIEW", "EXAMINATION_MANAGE", "EVENTS_VIEW", "REPORTING_VIEW")),
    TEACHER("Teacher", "Attendance, marks and assignments for assigned classes", false, Set.of(
            "PORTAL_TEACHER_ACCESS", "CORE_ACADEMIC_STRUCTURE_VIEW", "STUDENT_VIEW", "STUDENT_ATTENDANCE_TAKE",
            "STUDENT_ATTENDANCE_VIEW", "STUDENT_DISCIPLINE_MANAGE", "ACADEMICS_VIEW", "TIMETABLE_VIEW",
            "EXAMINATION_VIEW", "EXAMINATION_MARKS_ENTER", "EVENTS_VIEW")),
    ACCOUNTANT("Accountant", "Fees, payments, receipts and accounting", false, Set.of(
            "DASHBOARD_VIEW", "PORTAL_FINANCE_ACCESS", "CORE_SCHOOL_VIEW", "CORE_ACADEMIC_STRUCTURE_VIEW", "STUDENT_VIEW",
            "FINANCE_VIEW", "FINANCE_FEE_MANAGE", "FINANCE_INVOICE_MANAGE", "FINANCE_DISCOUNT_MANAGE",
            "FINANCE_PAYMENT_VIEW", "FINANCE_PAYMENT_CREATE", "PAYROLL_VIEW", "ACCOUNTING_VIEW",
            "ACCOUNTING_JOURNAL_POST", "ACCOUNTING_EXPENSE_REQUEST", "ACCOUNTING_BUDGET_MANAGE", "REPORTING_VIEW")),
    HR_OFFICER("HR Officer", "Staff records, leave, attendance and payroll preparation", false, Set.of(
            "DASHBOARD_VIEW", "CORE_SCHOOL_VIEW", "IDENTITY_USER_VIEW", "HR_EMPLOYEE_VIEW", "HR_EMPLOYEE_MANAGE",
            "HR_LEAVE_APPROVE", "HR_ATTENDANCE_MANAGE", "PAYROLL_VIEW", "PAYROLL_MANAGE", "REPORTING_VIEW")),
    PARENT("Parent", "Parent portal: own children only", false, Set.of("PORTAL_PARENT_ACCESS", "EVENTS_VIEW")),
    STUDENT("Student", "Student portal: own data only", false, Set.of("PORTAL_STUDENT_ACCESS", "EVENTS_VIEW", "TIMETABLE_VIEW")),
    LIBRARIAN("Librarian", "Library management", false, Set.of("LIBRARY_MANAGE", "STUDENT_VIEW", "CORE_ACADEMIC_STRUCTURE_VIEW")),
    STOREKEEPER("Storekeeper", "Store and inventory", false, Set.of("STORE_MANAGE", "ACCOUNTING_EXPENSE_REQUEST"));

    /** Permissions of these modules belong to the platform and are never granted to school roles. */
    public static final Set<String> PLATFORM_MODULES = Set.of("platform");
    /**
     * Self-service permissions: they only open the holder's own linked data (own children, own results),
     * so anyone allowed to manage users may grant them without holding them. They make no sense for a
     * school administrator, who therefore does not receive them.
     */
    public static final Set<String> SELF_SERVICE = Set.of("PORTAL_PARENT_ACCESS", "PORTAL_STUDENT_ACCESS");

    private final String roleName;
    private final String description;
    private final boolean allSchoolPermissions;
    private final Set<String> permissions;

    DefaultRole(String roleName, String description, boolean allSchoolPermissions, Set<String> permissions) {
        this.roleName = roleName;
        this.description = description;
        this.allSchoolPermissions = allSchoolPermissions;
        this.permissions = permissions;
    }

    public String roleName() {
        return roleName;
    }

    public String description() {
        return description;
    }

    /** True when the role receives every school-level permission (all except platform and portal-only ones). */
    public boolean allSchoolPermissions() {
        return allSchoolPermissions;
    }

    public Set<String> permissions() {
        return permissions;
    }
}
