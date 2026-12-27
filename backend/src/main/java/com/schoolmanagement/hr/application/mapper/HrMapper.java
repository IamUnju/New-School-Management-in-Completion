package com.schoolmanagement.hr.application.mapper;

import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.hr.application.dto.response.DepartmentResponse;
import com.schoolmanagement.hr.application.dto.response.EmployeeResponse;
import com.schoolmanagement.hr.application.dto.response.PositionResponse;
import com.schoolmanagement.hr.domain.model.Department;
import com.schoolmanagement.hr.domain.model.Employee;
import com.schoolmanagement.hr.domain.model.JobPosition;
import com.schoolmanagement.hr.domain.model.TeacherProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface HrMapper {

    DepartmentResponse toResponse(Department department);

    @Mapping(target = "departmentId", source = "department.id")
    @Mapping(target = "departmentName", source = "department.name")
    PositionResponse toResponse(JobPosition position);

    @Mapping(target = "fullName", expression = "java(employee.fullName())")
    @Mapping(target = "departmentId", source = "department.id")
    @Mapping(target = "departmentName", source = "department.name")
    @Mapping(target = "positionId", source = "position.id")
    @Mapping(target = "positionName", source = "position.name")
    @Mapping(target = "hasLogin", expression = "java(employee.getUserId() != null)")
    @Mapping(target = "teacher", source = "teacherProfile")
    EmployeeResponse toResponse(Employee employee);

    EmployeeResponse.Teacher toResponse(TeacherProfile profile);

    @Mapping(target = "fullName", expression = "java(employee.fullName())")
    @Mapping(target = "teacher", expression = "java(employee.isTeacher())")
    @Mapping(target = "maxPeriodsPerWeek", source = "teacherProfile.maxPeriodsPerWeek")
    @Mapping(target = "specialization", source = "teacherProfile.specialization")
    HrApi.EmployeeSummary toSummary(Employee employee);
}
