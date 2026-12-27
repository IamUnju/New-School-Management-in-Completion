package com.schoolmanagement.hr.infrastructure.adapter;

import com.schoolmanagement.core.ClassTeacherDirectory;
import com.schoolmanagement.hr.HrApi;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Lets core validate and name class teachers without depending on HR. */
@Component
class HrClassTeacherDirectory implements ClassTeacherDirectory {

    private final HrApi hr;

    HrClassTeacherDirectory(HrApi hr) {
        this.hr = hr;
    }

    @Override
    public Optional<TeacherEntry> findTeacher(UUID employeeId) {
        return hr.findEmployee(employeeId).map(e -> new TeacherEntry(e.id(), e.fullName(), e.active()));
    }

    @Override
    public Map<UUID, String> names(Collection<UUID> employeeIds) {
        return hr.findEmployees(employeeIds).stream()
                .collect(Collectors.toMap(HrApi.EmployeeSummary::id, HrApi.EmployeeSummary::fullName));
    }
}
