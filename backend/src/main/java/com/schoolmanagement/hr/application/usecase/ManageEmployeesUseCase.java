package com.schoolmanagement.hr.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.application.dto.request.EmployeeLoginRequest;
import com.schoolmanagement.hr.application.dto.request.EmployeeRequest;
import com.schoolmanagement.hr.application.dto.request.TeacherProfileRequest;
import com.schoolmanagement.hr.application.dto.response.EmployeeResponse;
import com.schoolmanagement.hr.application.mapper.HrMapper;
import com.schoolmanagement.hr.domain.model.Employee;
import com.schoolmanagement.hr.domain.model.EmploymentStatus;
import com.schoolmanagement.hr.domain.repository.EmployeeRepository;
import com.schoolmanagement.identity.DefaultRole;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.NewUserAccount;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.numbering.NumberSequenceService;
import com.schoolmanagement.shared.numbering.SequenceType;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Staff records (Phase 3 minimum): employees, teacher profiles and teacher logins. */
@Service
public class ManageEmployeesUseCase {

    private static final Set<String> SORTABLE = Set.of("firstName", "lastName", "employeeNumber", "employmentDate");

    private final EmployeeRepository employees;
    private final ManageOrganisationUseCase organisation;
    private final NumberSequenceService numbers;
    private final CoreApi core;
    private final IdentityApi identity;
    private final HrMapper mapper;

    public ManageEmployeesUseCase(EmployeeRepository employees, ManageOrganisationUseCase organisation,
                                  NumberSequenceService numbers, CoreApi core, IdentityApi identity, HrMapper mapper) {
        this.employees = employees;
        this.organisation = organisation;
        this.numbers = numbers;
        this.core = core;
        this.identity = identity;
        this.mapper = mapper;
    }

    public record Filter(String query, EmploymentStatus status, UUID departmentId, boolean teachersOnly) {
    }

    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> search(Filter filter, Pageable pageable) {
        String like = "";
        if (filter.query() != null && !filter.query().isBlank()) {
            String q = filter.query().trim();
            like = "%" + (PhoneNumbers.isValid(q) ? PhoneNumbers.normalize(q) : q.toLowerCase(Locale.ROOT)) + "%";
        }
        return PageResponse.from(employees.search(like, filter.status(), filter.departmentId(), filter.teachersOnly(),
                PageRequests.of(pageable, SORTABLE, Sort.by("firstName", "lastName"))), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeResponse get(UUID id) {
        return mapper.toResponse(require(id));
    }

    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        UUID schoolId = TenantContext.requireSchoolId();
        String code = core.findSchool(schoolId).map(CoreApi.SchoolSummary::code)
                .orElseThrow(() -> new IllegalStateException("School not found"));
        String number = numbers.nextFormatted(schoolId, SequenceType.EMPLOYEE, "", code.toUpperCase(Locale.ROOT) + "/EMP/", 4);
        Employee employee = new Employee(number, details(request));
        employee.setPaymentDetails(request.bankName(), request.bankAccountNumber(), request.tinNumber(), request.nssfNumber());
        if (request.teacher() != null) {
            applyTeacher(employee, request.teacher());
        }
        return mapper.toResponse(employees.save(employee));
    }

    @Transactional
    public EmployeeResponse update(UUID id, EmployeeRequest request) {
        Employee employee = require(id);
        employee.update(details(request));
        employee.setPaymentDetails(request.bankName(), request.bankAccountNumber(), request.tinNumber(), request.nssfNumber());
        if (request.teacher() != null) {
            applyTeacher(employee, request.teacher());
        }
        return mapper.toResponse(employee);
    }

    @Transactional
    public EmployeeResponse setTeacherProfile(UUID id, TeacherProfileRequest request) {
        Employee employee = require(id);
        applyTeacher(employee, request);
        return mapper.toResponse(employee);
    }

    @Transactional
    public EmployeeResponse removeTeacherProfile(UUID id) {
        Employee employee = require(id);
        employee.removeTeacherProfile();
        return mapper.toResponse(employee);
    }

    @Transactional
    public EmployeeResponse changeStatus(UUID id, EmploymentStatus status) {
        Employee employee = require(id);
        employee.changeStatus(status);
        return mapper.toResponse(employee);
    }

    /** Creates a login with the Teacher role, linked to the employee. */
    @Transactional
    public EmployeeResponse createLogin(UUID id, EmployeeLoginRequest request) {
        Employee employee = require(id);
        if (employee.getUserId() != null) {
            employee.linkUserAccount(employee.getUserId()); // throws LOGIN_EXISTS
        }
        UUID userId = identity.createUserAccount(new NewUserAccount(TenantContext.requireSchoolId(), request.username(),
                employee.getEmail(), employee.getPhone(), request.password(), employee.getFirstName(), employee.getLastName(),
                Set.of(DefaultRole.TEACHER)));
        employee.linkUserAccount(userId);
        return mapper.toResponse(employee);
    }

    private void applyTeacher(Employee employee, TeacherProfileRequest teacher) {
        employee.makeTeacher(teacher.registrationNumber(), teacher.specialization(), teacher.maxPeriodsPerWeek());
    }

    private Employee.Details details(EmployeeRequest r) {
        return new Employee.Details(r.firstName(), r.middleName(), r.lastName(), r.gender(), r.dateOfBirth(), r.phone(),
                r.email(), organisation.optionalDepartment(r.departmentId()), organisation.optionalPosition(r.positionId()),
                r.employmentDate());
    }

    Employee require(UUID id) {
        return employees.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Employee", id));
    }
}
