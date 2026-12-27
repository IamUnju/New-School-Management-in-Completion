package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.domain.model.StudentFeeAccount;
import com.schoolmanagement.finance.domain.repository.StudentFeeAccountRepository;
import com.schoolmanagement.finance.domain.service.ControlNumbers;
import com.schoolmanagement.shared.numbering.NumberSequenceService;
import com.schoolmanagement.shared.numbering.SequenceType;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Student fee accounts: created once per student with a permanent control number. */
@Service
public class FeeAccounts {

    private final StudentFeeAccountRepository accounts;
    private final NumberSequenceService numbers;
    private final CoreApi core;
    private final StudentsApi students;

    public FeeAccounts(StudentFeeAccountRepository accounts, NumberSequenceService numbers, CoreApi core,
                       StudentsApi students) {
        this.accounts = accounts;
        this.numbers = numbers;
        this.core = core;
        this.students = students;
    }

    /** The student's account, created (with its control number) if it does not exist yet. */
    @Transactional(propagation = Propagation.REQUIRED)
    public StudentFeeAccount ensure(UUID studentId) {
        return accounts.findByStudentId(studentId).orElseGet(() -> create(studentId));
    }

    /** The account locked FOR UPDATE until the transaction ends; created first if needed. */
    @Transactional(propagation = Propagation.REQUIRED)
    public StudentFeeAccount lock(UUID studentId) {
        return accounts.lockByStudentId(studentId).orElseGet(() -> {
            create(studentId);
            return accounts.lockByStudentId(studentId).orElseThrow();
        });
    }

    private StudentFeeAccount create(UUID studentId) {
        if (students.findStudent(studentId).isEmpty()) {
            throw new ResourceNotFoundException("Student", studentId);
        }
        UUID schoolId = TenantContext.requireSchoolId();
        CoreApi.SchoolSummary school = core.findSchool(schoolId).orElseThrow();
        String controlNumber = ControlNumbers.format(school.code(), numbers.next(schoolId, SequenceType.CONTROL_NUMBER));
        accounts.insertIfAbsent(com.schoolmanagement.shared.domain.UuidV7.generate(), schoolId, studentId,
                school.currencyCode(), controlNumber);
        return accounts.findByStudentId(studentId).orElseThrow();
    }
}
