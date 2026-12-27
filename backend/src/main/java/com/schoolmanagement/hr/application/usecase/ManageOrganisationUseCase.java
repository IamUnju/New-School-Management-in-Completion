package com.schoolmanagement.hr.application.usecase;

import com.schoolmanagement.hr.application.dto.request.DepartmentRequest;
import com.schoolmanagement.hr.application.dto.request.PositionRequest;
import com.schoolmanagement.hr.application.dto.response.DepartmentResponse;
import com.schoolmanagement.hr.application.dto.response.PositionResponse;
import com.schoolmanagement.hr.application.mapper.HrMapper;
import com.schoolmanagement.hr.domain.model.Department;
import com.schoolmanagement.hr.domain.model.JobPosition;
import com.schoolmanagement.hr.domain.repository.DepartmentRepository;
import com.schoolmanagement.hr.domain.repository.JobPositionRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Departments and job positions. */
@Service
public class ManageOrganisationUseCase {

    /** Created on first use so a new school has a sensible starting point. */
    static final List<String> DEFAULT_DEPARTMENTS = List.of("Administration", "Academic", "Finance", "Support Services");

    private final DepartmentRepository departments;
    private final JobPositionRepository positions;
    private final HrMapper mapper;

    public ManageOrganisationUseCase(DepartmentRepository departments, JobPositionRepository positions, HrMapper mapper) {
        this.departments = departments;
        this.positions = positions;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> departments() {
        return departments.findAllByOrderByNameAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public List<DepartmentResponse> createDefaults() {
        DEFAULT_DEPARTMENTS.stream().filter(name -> !departments.existsByNameIgnoreCase(name))
                .forEach(name -> departments.save(new Department(name)));
        return departments();
    }

    @Transactional
    public DepartmentResponse createDepartment(DepartmentRequest request) {
        if (departments.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessRuleViolationException("DEPARTMENT_EXISTS", "This department already exists.");
        }
        return mapper.toResponse(departments.save(new Department(request.name())));
    }

    @Transactional
    public DepartmentResponse renameDepartment(UUID id, DepartmentRequest request) {
        Department department = department(id);
        if (!department.getName().equalsIgnoreCase(request.name().trim()) && departments.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessRuleViolationException("DEPARTMENT_EXISTS", "This department already exists.");
        }
        department.rename(request.name());
        return mapper.toResponse(department);
    }

    @Transactional(readOnly = true)
    public List<PositionResponse> positions() {
        return positions.findAllByOrderByNameAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public PositionResponse createPosition(PositionRequest request) {
        if (positions.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessRuleViolationException("POSITION_EXISTS", "This position already exists.");
        }
        return mapper.toResponse(positions.save(new JobPosition(request.name(), optionalDepartment(request.departmentId()))));
    }

    @Transactional
    public PositionResponse updatePosition(UUID id, PositionRequest request) {
        JobPosition position = positions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Position", id));
        if (!position.getName().equalsIgnoreCase(request.name().trim()) && positions.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessRuleViolationException("POSITION_EXISTS", "This position already exists.");
        }
        position.update(request.name(), optionalDepartment(request.departmentId()));
        return mapper.toResponse(position);
    }

    Department department(UUID id) {
        return departments.findById(id).orElseThrow(() -> new ResourceNotFoundException("Department", id));
    }

    Department optionalDepartment(UUID id) {
        return id == null ? null : department(id);
    }

    JobPosition optionalPosition(UUID id) {
        return id == null ? null : positions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Position", id));
    }
}
