package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.students.application.dto.request.AdmitStudentRequest;
import com.schoolmanagement.students.application.dto.request.StudentDetailsRequest;
import com.schoolmanagement.students.application.dto.response.StudentProfileResponse;
import com.schoolmanagement.students.domain.model.Student;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admits a new student: admission number, guardians and the first enrollment. */
@Service
public class AdmitStudentUseCase {

    private final AdmissionService admission;
    private final StudentViews views;

    public AdmitStudentUseCase(AdmissionService admission, StudentViews views) {
        this.admission = admission;
        this.views = views;
    }

    @Transactional
    public StudentProfileResponse admit(AdmitStudentRequest request) {
        StudentDetailsRequest s = request.student();
        AdmissionService.Result result = admission.admit(new AdmissionService.Admission(
                details(s), s.admissionDate(), request.admissionNumber(), request.classId(), request.isBoarder(),
                request.address(),
                request.guardians().stream().map(g -> new AdmissionService.GuardianSpec(g.guardianId(), g.guardian(),
                        g.relationship(), g.primary(), g.feePayer())).toList()));
        return views.profile(result.student(), result.enrollment(), views.names());
    }

    static Student.PersonalDetails details(StudentDetailsRequest s) {
        return new Student.PersonalDetails(s.firstName(), s.middleName(), s.lastName(), s.gender(), s.dateOfBirth(),
                s.nationality());
    }
}
