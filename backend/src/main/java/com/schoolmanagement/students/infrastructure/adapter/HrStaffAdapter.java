package com.schoolmanagement.students.infrastructure.adapter;

import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.students.application.port.StaffPort;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
class HrStaffAdapter implements StaffPort {

    private final HrApi hr;

    HrStaffAdapter(HrApi hr) {
        this.hr = hr;
    }

    @Override
    public Optional<UUID> employeeIdOfUser(UUID userId) {
        return hr.findByUserId(userId).map(HrApi.EmployeeSummary::id);
    }
}
