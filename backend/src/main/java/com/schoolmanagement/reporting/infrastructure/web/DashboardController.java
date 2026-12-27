package com.schoolmanagement.reporting.infrastructure.web;

import com.schoolmanagement.reporting.application.dto.response.DashboardResponses;
import com.schoolmanagement.reporting.application.usecase.DashboardUseCase;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dashboards (cached for two minutes per school). Figures a viewer may not see are removed per request: fees need
 * FINANCE_VIEW, salaries need PAYROLL_VIEW.
 */
@RestController
@RequestMapping("/api/v1/dashboards")
@Tag(name = "Dashboards")
class DashboardController {

    private final DashboardUseCase dashboards;

    DashboardController(DashboardUseCase dashboards) {
        this.dashboards = dashboards;
    }

    @GetMapping("/school")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW') or hasAuthority('REPORTING_VIEW')")
    @Operation(summary = "Administrator / head teacher: students, attendance, fees this term, staff, latest results, upcoming events")
    ApiResponse<DashboardResponses.SchoolDashboard> school() {
        DashboardResponses.SchoolDashboard dashboard = dashboards.school();
        return ApiResponse.of(CurrentUser.require().hasPermission("FINANCE_VIEW") ? dashboard : dashboard.withoutFees());
    }

    @GetMapping("/finance")
    @PreAuthorize("hasAuthority('FINANCE_VIEW') or (hasAuthority('REPORTING_VIEW') and hasAuthority('FINANCE_PAYMENT_VIEW'))")
    @Operation(summary = "Accountant: collections, collection rate by grade level, debtors ageing, cash position, expenses")
    ApiResponse<DashboardResponses.FinanceDashboard> finance() {
        return ApiResponse.of(dashboards.finance());
    }

    @GetMapping("/hr")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    @Operation(summary = "HR: headcount, staff attendance and leave today, contracts ending, payroll of the last months")
    ApiResponse<DashboardResponses.HrDashboard> hr() {
        DashboardResponses.HrDashboard dashboard = dashboards.hr();
        return ApiResponse.of(CurrentUser.require().hasPermission("PAYROLL_VIEW") ? dashboard : dashboard.withoutPayroll());
    }
}
