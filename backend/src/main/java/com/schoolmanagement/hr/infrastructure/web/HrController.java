package com.schoolmanagement.hr.infrastructure.web;

import com.schoolmanagement.hr.application.dto.request.DepartmentRequest;
import com.schoolmanagement.hr.application.dto.request.EmployeeLoginRequest;
import com.schoolmanagement.hr.application.dto.request.EmployeeRequest;
import com.schoolmanagement.hr.application.dto.request.EmployeeStatusRequest;
import com.schoolmanagement.hr.application.dto.request.PositionRequest;
import com.schoolmanagement.hr.application.dto.request.TeacherProfileRequest;
import com.schoolmanagement.hr.application.dto.response.DepartmentResponse;
import com.schoolmanagement.hr.application.dto.response.EmployeeResponse;
import com.schoolmanagement.hr.application.dto.response.PositionResponse;
import com.schoolmanagement.hr.application.usecase.ManageEmployeesUseCase;
import com.schoolmanagement.hr.application.usecase.ManageOrganisationUseCase;
import com.schoolmanagement.hr.domain.model.EmploymentStatus;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Staff records needed by academics and timetable (full HR comes in Phase 6). */
@RestController
@RequestMapping("/api/v1/hr")
@Tag(name = "HR")
class HrController {

    private final ManageEmployeesUseCase employees;
    private final ManageOrganisationUseCase organisation;

    HrController(ManageEmployeesUseCase employees, ManageOrganisationUseCase organisation) {
        this.employees = employees;
        this.organisation = organisation;
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    PageResponse<EmployeeResponse> search(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) EmploymentStatus status,
                                          @RequestParam(required = false) UUID departmentId,
                                          @RequestParam(defaultValue = "false") boolean teachersOnly,
                                          Pageable pageable) {
        return employees.search(new ManageEmployeesUseCase.Filter(q, status, departmentId, teachersOnly), pageable);
    }

    @GetMapping("/employees/{id}")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<EmployeeResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(employees.get(id));
    }

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    @Operation(summary = "Register an employee (number {SCHOOL}/EMP/{NNNN}); include 'teacher' for teaching staff")
    ApiResponse<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        return ApiResponse.of(employees.create(request));
    }

    @PutMapping("/employees/{id}")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<EmployeeResponse> update(@PathVariable UUID id, @Valid @RequestBody EmployeeRequest request) {
        return ApiResponse.of(employees.update(id, request));
    }

    @PutMapping("/employees/{id}/teacher-profile")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<EmployeeResponse> teacherProfile(@PathVariable UUID id, @Valid @RequestBody TeacherProfileRequest request) {
        return ApiResponse.of(employees.setTeacherProfile(id, request));
    }

    @DeleteMapping("/employees/{id}/teacher-profile")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<EmployeeResponse> removeTeacherProfile(@PathVariable UUID id) {
        return ApiResponse.of(employees.removeTeacherProfile(id));
    }

    @PostMapping("/employees/{id}/status")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<EmployeeResponse> status(@PathVariable UUID id, @Valid @RequestBody EmployeeStatusRequest request) {
        return ApiResponse.of(employees.changeStatus(id, request.status()));
    }

    @PostMapping("/employees/{id}/login")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE') and hasAuthority('IDENTITY_USER_MANAGE')")
    @Operation(summary = "Create a login with the Teacher role for this employee")
    ApiResponse<EmployeeResponse> login(@PathVariable UUID id, @Valid @RequestBody EmployeeLoginRequest request) {
        return ApiResponse.of(employees.createLogin(id, request));
    }

    // ---- departments and positions

    @GetMapping("/departments")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<List<DepartmentResponse>> departments() {
        return ApiResponse.of(organisation.departments());
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<DepartmentResponse> createDepartment(@Valid @RequestBody DepartmentRequest request) {
        return ApiResponse.of(organisation.createDepartment(request));
    }

    @PostMapping("/departments/defaults")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    @Operation(summary = "Create the default departments that do not exist yet")
    ApiResponse<List<DepartmentResponse>> defaults() {
        return ApiResponse.of(organisation.createDefaults());
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<DepartmentResponse> renameDepartment(@PathVariable UUID id, @Valid @RequestBody DepartmentRequest request) {
        return ApiResponse.of(organisation.renameDepartment(id, request));
    }

    @GetMapping("/positions")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<List<PositionResponse>> positions() {
        return ApiResponse.of(organisation.positions());
    }

    @PostMapping("/positions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<PositionResponse> createPosition(@Valid @RequestBody PositionRequest request) {
        return ApiResponse.of(organisation.createPosition(request));
    }

    @PutMapping("/positions/{id}")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<PositionResponse> updatePosition(@PathVariable UUID id, @Valid @RequestBody PositionRequest request) {
        return ApiResponse.of(organisation.updatePosition(id, request));
    }
}
