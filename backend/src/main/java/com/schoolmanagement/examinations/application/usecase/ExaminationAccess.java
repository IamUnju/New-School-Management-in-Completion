package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Record-level rules: a teacher works only with the class subjects assigned to them; users holding
 * EXAMINATION_MANAGE work with every class subject.
 */
@Component
public class ExaminationAccess {

    public static final String MANAGE = "EXAMINATION_MANAGE";
    public static final String MARKS_ENTER = "EXAMINATION_MARKS_ENTER";
    public static final String RESULTS_APPROVE = "EXAMINATION_RESULTS_APPROVE";

    private final AcademicsApi academics;
    private final HrApi hr;

    public ExaminationAccess(AcademicsApi academics, HrApi hr) {
        this.academics = academics;
        this.hr = hr;
    }

    public boolean manager() {
        return CurrentUser.find().map(u -> u.hasPermission(MANAGE)).orElse(false);
    }

    public boolean has(String permission) {
        return CurrentUser.find().map(u -> u.hasPermission(permission)).orElse(false);
    }

    /** The employee record of the signed-in user (teachers), if any. */
    public Optional<UUID> currentEmployeeId() {
        return CurrentUser.find().map(AuthenticatedUser::userId).flatMap(hr::findByUserId).map(HrApi.EmployeeSummary::id);
    }

    public boolean canWork(UUID classSubjectId) {
        if (manager()) {
            return true;
        }
        if (!has(MARKS_ENTER)) {
            return false;
        }
        return currentEmployeeId().map(e -> academics.isTeacherOfClassSubject(e, classSubjectId)).orElse(false);
    }

    public void requireWork(UUID classSubjectId) {
        if (!canWork(classSubjectId)) {
            throw new AccessDeniedException("You can only work with the subjects assigned to you.");
        }
    }
}
