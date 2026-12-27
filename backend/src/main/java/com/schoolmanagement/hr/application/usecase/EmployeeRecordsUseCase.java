package com.schoolmanagement.hr.application.usecase;

import com.schoolmanagement.hr.application.dto.request.HrRequests;
import com.schoolmanagement.hr.application.dto.response.HrResponses;
import com.schoolmanagement.hr.domain.model.ContractStatus;
import com.schoolmanagement.hr.domain.model.Employee;
import com.schoolmanagement.hr.domain.model.EmployeeContract;
import com.schoolmanagement.hr.domain.model.EmployeeDocument;
import com.schoolmanagement.hr.domain.model.EmployeeQualification;
import com.schoolmanagement.hr.domain.repository.ContractRepository;
import com.schoolmanagement.hr.domain.repository.EmployeeDocumentRepository;
import com.schoolmanagement.hr.domain.repository.QualificationRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.storage.StorageCategory;
import com.schoolmanagement.shared.storage.UploadedFiles;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Contracts, qualifications and documents of an employee. */
@Service
public class EmployeeRecordsUseCase {

    /** Contracts ending within this many days are flagged. */
    public static final int EXPIRY_WARNING_DAYS = 60;

    private final ManageEmployeesUseCase employees;
    private final ContractRepository contracts;
    private final QualificationRepository qualifications;
    private final EmployeeDocumentRepository documents;
    private final UploadedFiles files;
    private final Clock clock;

    public EmployeeRecordsUseCase(ManageEmployeesUseCase employees, ContractRepository contracts,
                                  QualificationRepository qualifications, EmployeeDocumentRepository documents,
                                  UploadedFiles files, Clock clock) {
        this.employees = employees;
        this.contracts = contracts;
        this.qualifications = qualifications;
        this.documents = documents;
        this.files = files;
        this.clock = clock;
    }

    // ---- contracts

    @Transactional(readOnly = true)
    public List<HrResponses.ContractResponse> contracts(UUID employeeId) {
        employees.require(employeeId);
        LocalDate today = LocalDate.now(clock);
        return contracts.findByEmployee(employeeId).stream().map(c -> toResponse(c, today)).toList();
    }

    /** Adds a contract; the employee's active contract (if any) ends the day before the new one starts. */
    @Transactional
    public HrResponses.ContractResponse addContract(UUID employeeId, HrRequests.ContractRequest request) {
        Employee employee = employees.require(employeeId);
        for (EmployeeContract existing : contracts.findByEmployee(employeeId)) {
            if (existing.getStatus() == ContractStatus.ACTIVE) {
                if (!request.startDate().isAfter(existing.getStartDate())) {
                    throw new BusinessRuleViolationException("CONTRACT_OVERLAP",
                            "The new contract must start after the current contract started.");
                }
                existing.end(request.startDate().minusDays(1), false);
            }
        }
        contracts.flush();
        EmployeeContract contract = contracts.save(new EmployeeContract(employee, request.type(), request.startDate(),
                request.endDate(), request.basicSalary(), request.notes(), OffsetDateTime.now(clock)));
        return toResponse(contract, LocalDate.now(clock));
    }

    @Transactional
    public HrResponses.ContractResponse endContract(UUID employeeId, UUID contractId, HrRequests.EndContractRequest request) {
        employees.require(employeeId);
        EmployeeContract contract = contracts.findByEmployee(employeeId).stream().filter(c -> c.getId().equals(contractId))
                .findFirst().orElseThrow(() -> new ResourceNotFoundException("Contract", contractId));
        contract.end(request.endDate() == null ? LocalDate.now(clock) : request.endDate(), request.terminated());
        return toResponse(contract, LocalDate.now(clock));
    }

    /** Active contracts that end within {@link #EXPIRY_WARNING_DAYS} days (or have already passed their end date). */
    @Transactional(readOnly = true)
    public List<HrResponses.ExpiringContract> expiring() {
        LocalDate today = LocalDate.now(clock);
        return contracts.findExpiring(TenantContext.requireSchoolId(), today.plusDays(EXPIRY_WARNING_DAYS)).stream()
                .map(c -> new HrResponses.ExpiringContract(c.getEmployee().getId(), c.getEmployee().getEmployeeNumber(),
                        c.getEmployee().fullName(), c.getType().name(), c.getEndDate()))
                .toList();
    }

    private static HrResponses.ContractResponse toResponse(EmployeeContract c, LocalDate today) {
        return new HrResponses.ContractResponse(c.getId(), c.getType().name(), c.getStartDate(), c.getEndDate(),
                c.getBasicSalary(), c.getStatus().name(), c.getNotes(), c.expiresWithin(today, EXPIRY_WARNING_DAYS));
    }

    // ---- qualifications

    @Transactional(readOnly = true)
    public List<HrResponses.QualificationResponse> qualifications(UUID employeeId) {
        employees.require(employeeId);
        return qualifications.findByEmployee(employeeId).stream().map(EmployeeRecordsUseCase::toResponse).toList();
    }

    @Transactional
    public HrResponses.QualificationResponse addQualification(UUID employeeId, HrRequests.QualificationRequest request) {
        Employee employee = employees.require(employeeId);
        return toResponse(qualifications.save(new EmployeeQualification(employee, request.name(), request.level(),
                request.institution(), request.completionYear())));
    }

    @Transactional
    public void deleteQualification(UUID employeeId, UUID qualificationId) {
        employees.require(employeeId);
        EmployeeQualification q = qualifications.findByEmployee(employeeId).stream()
                .filter(x -> x.getId().equals(qualificationId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Qualification", qualificationId));
        qualifications.delete(q);
    }

    private static HrResponses.QualificationResponse toResponse(EmployeeQualification q) {
        return new HrResponses.QualificationResponse(q.getId(), q.getName(), q.getLevel(), q.getInstitution(),
                q.getCompletionYear() == null ? null : q.getCompletionYear().intValue());
    }

    // ---- documents

    @Transactional(readOnly = true)
    public List<HrResponses.DocumentResponse> documents(UUID employeeId) {
        employees.require(employeeId);
        return documents.findByEmployee(employeeId).stream()
                .map(d -> new HrResponses.DocumentResponse(d.getId(), d.getType(), d.getFileName(), d.getUploadedAt())).toList();
    }

    @Transactional
    public HrResponses.DocumentResponse upload(UUID employeeId, String type, UploadedFiles.Incoming file) {
        Employee employee = employees.require(employeeId);
        String kind = type == null || type.isBlank() ? "OTHER" : type.trim().toUpperCase(Locale.ROOT);
        if (!kind.matches("[A-Z_]{2,50}")) {
            throw new BusinessRuleViolationException("INVALID_TYPE", "The document type is not valid.");
        }
        String key = files.store(StorageCategory.EMPLOYEE_DOCUMENTS, file);
        EmployeeDocument document = documents.save(new EmployeeDocument(employee, kind, key,
                UploadedFiles.cleanName(file.filename()), OffsetDateTime.now(clock)));
        return new HrResponses.DocumentResponse(document.getId(), document.getType(), document.getFileName(), document.getUploadedAt());
    }

    @Transactional(readOnly = true)
    public UploadedFiles.Download download(UUID employeeId, UUID documentId) {
        EmployeeDocument document = document(employeeId, documentId);
        return files.open(document.getStorageKey(), document.getFileName());
    }

    @Transactional
    public void deleteDocument(UUID employeeId, UUID documentId) {
        EmployeeDocument document = document(employeeId, documentId);
        documents.delete(document);
        files.deleteAfterCommit(document.getStorageKey());
    }

    private EmployeeDocument document(UUID employeeId, UUID documentId) {
        employees.require(employeeId);
        return documents.findByEmployee(employeeId).stream().filter(d -> d.getId().equals(documentId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
    }
}
