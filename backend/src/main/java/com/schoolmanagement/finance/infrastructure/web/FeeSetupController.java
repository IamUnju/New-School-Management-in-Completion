package com.schoolmanagement.finance.infrastructure.web;

import com.schoolmanagement.finance.application.dto.request.CopyFeeStructuresRequest;
import com.schoolmanagement.finance.application.dto.request.FeeCategoryRequest;
import com.schoolmanagement.finance.application.dto.request.FeeStructureRequest;
import com.schoolmanagement.finance.application.dto.request.ScholarshipRequest;
import com.schoolmanagement.finance.application.dto.response.FeeCategoryResponse;
import com.schoolmanagement.finance.application.dto.response.FeeStructureResponse;
import com.schoolmanagement.finance.application.dto.response.ScholarshipResponse;
import com.schoolmanagement.finance.application.usecase.ManageFeeSetupUseCase;
import com.schoolmanagement.finance.application.usecase.SetupFinanceDefaultsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import java.util.Map;
import java.util.UUID;

/** Fee categories, fee structures and scholarship programmes. */
@RestController
@RequestMapping("/api/v1/finance")
@Tag(name = "Finance – fee setup")
class FeeSetupController {

    private final ManageFeeSetupUseCase setup;
    private final SetupFinanceDefaultsUseCase defaults;

    FeeSetupController(ManageFeeSetupUseCase setup, SetupFinanceDefaultsUseCase defaults) {
        this.setup = setup;
        this.defaults = defaults;
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    ApiResponse<List<FeeCategoryResponse>> categories() {
        return ApiResponse.of(setup.categories());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    ApiResponse<FeeCategoryResponse> createCategory(@Valid @RequestBody FeeCategoryRequest request) {
        return ApiResponse.of(setup.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    ApiResponse<FeeCategoryResponse> updateCategory(@PathVariable UUID id, @Valid @RequestBody FeeCategoryRequest request) {
        return ApiResponse.of(setup.updateCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    void deleteCategory(@PathVariable UUID id) {
        setup.deleteCategory(id);
    }

    @PostMapping("/categories/load-defaults")
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    @Operation(summary = "Create the default fee categories that are missing (Tuition, Examination, Boarding, Transport, Meals, Uniform)")
    ApiResponse<Map<String, Integer>> loadDefaults() {
        return ApiResponse.of(Map.of("created", defaults.apply()));
    }

    @GetMapping("/structures")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    ApiResponse<List<FeeStructureResponse>> structures(@RequestParam UUID academicYearId) {
        return ApiResponse.of(setup.structures(academicYearId));
    }

    @GetMapping("/structures/{id}")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    ApiResponse<FeeStructureResponse> structure(@PathVariable UUID id) {
        return ApiResponse.of(setup.structure(id));
    }

    @PostMapping("/structures")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    @Operation(summary = "Create a DRAFT fee structure; items without a term are charged once a year")
    ApiResponse<FeeStructureResponse> createStructure(@Valid @RequestBody FeeStructureRequest request) {
        return ApiResponse.of(setup.createStructure(request));
    }

    @PutMapping("/structures/{id}")
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    ApiResponse<FeeStructureResponse> updateStructure(@PathVariable UUID id, @Valid @RequestBody FeeStructureRequest request) {
        return ApiResponse.of(setup.updateStructure(id, request));
    }

    @DeleteMapping("/structures/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    void deleteStructure(@PathVariable UUID id) {
        setup.deleteStructure(id);
    }

    @PostMapping("/structures/{id}/activate")
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    @Operation(summary = "Activate a draft (the previously active structure of the grade level is archived)")
    ApiResponse<FeeStructureResponse> activate(@PathVariable UUID id) {
        return ApiResponse.of(setup.activate(id));
    }

    @PostMapping("/structures/{id}/archive")
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    ApiResponse<FeeStructureResponse> archive(@PathVariable UUID id) {
        return ApiResponse.of(setup.archive(id));
    }

    @PostMapping("/structures/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    ApiResponse<FeeStructureResponse> duplicate(@PathVariable UUID id) {
        return ApiResponse.of(setup.duplicate(id));
    }

    @PostMapping("/structures/copy")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINANCE_FEE_MANAGE')")
    @Operation(summary = "Copy last year's fee structures into drafts for a new year")
    ApiResponse<List<FeeStructureResponse>> copy(@Valid @RequestBody CopyFeeStructuresRequest request) {
        return ApiResponse.of(setup.copyFromYear(request));
    }

    @GetMapping("/scholarships")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    ApiResponse<List<ScholarshipResponse>> scholarships() {
        return ApiResponse.of(setup.scholarships());
    }

    @PostMapping("/scholarships")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINANCE_DISCOUNT_MANAGE')")
    ApiResponse<ScholarshipResponse> createScholarship(@Valid @RequestBody ScholarshipRequest request) {
        return ApiResponse.of(setup.createScholarship(request));
    }

    @PutMapping("/scholarships/{id}")
    @PreAuthorize("hasAuthority('FINANCE_DISCOUNT_MANAGE')")
    ApiResponse<ScholarshipResponse> updateScholarship(@PathVariable UUID id, @Valid @RequestBody ScholarshipRequest request) {
        return ApiResponse.of(setup.updateScholarship(id, request));
    }

    @DeleteMapping("/scholarships/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('FINANCE_DISCOUNT_MANAGE')")
    void deleteScholarship(@PathVariable UUID id) {
        setup.deleteScholarship(id);
    }
}
