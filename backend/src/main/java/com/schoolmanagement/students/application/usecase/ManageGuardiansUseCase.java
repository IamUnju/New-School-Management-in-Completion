package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.students.application.dto.request.GuardianLinkRequest;
import com.schoolmanagement.students.application.dto.request.GuardianRequest;
import com.schoolmanagement.students.application.dto.request.PortalAccountRequest;
import com.schoolmanagement.students.application.dto.request.UpdateGuardianLinkRequest;
import com.schoolmanagement.students.application.dto.response.GuardianLinkResponse;
import com.schoolmanagement.students.application.dto.response.GuardianResponse;
import com.schoolmanagement.students.application.dto.response.StudentListItem;
import com.schoolmanagement.students.application.mapper.StudentsMapper;
import com.schoolmanagement.students.application.port.PortalAccountPort;
import com.schoolmanagement.students.domain.model.Guardian;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentGuardian;
import com.schoolmanagement.students.domain.repository.GuardianRepository;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Guardians, their links to students (one primary contact per student) and parent portal accounts. */
@Service
public class ManageGuardiansUseCase {

    private static final Set<String> SORTABLE = Set.of("firstName", "lastName", "phone");

    private final GuardianRepository guardians;
    private final StudentRepository students;
    private final GuardianResolver resolver;
    private final StudentAccess access;
    private final StudentViews views;
    private final StudentsMapper mapper;
    private final PortalAccountPort portalAccounts;

    public ManageGuardiansUseCase(GuardianRepository guardians, StudentRepository students, GuardianResolver resolver,
                                  StudentAccess access, StudentViews views, StudentsMapper mapper,
                                  PortalAccountPort portalAccounts) {
        this.guardians = guardians;
        this.students = students;
        this.resolver = resolver;
        this.access = access;
        this.views = views;
        this.mapper = mapper;
        this.portalAccounts = portalAccounts;
    }

    /** Search by name or phone (any phone format: 0754..., +255754...). */
    @Transactional(readOnly = true)
    public PageResponse<GuardianResponse> search(String query, Pageable pageable) {
        String like = "";
        if (query != null && !query.isBlank()) {
            String q = query.trim();
            like = "%" + (PhoneNumbers.isValid(q) ? PhoneNumbers.normalize(q) : q.toLowerCase(Locale.ROOT)) + "%";
        }
        return PageResponse.from(guardians.search(like, PageRequests.of(pageable, SORTABLE, Sort.by("firstName", "lastName"))),
                g -> mapper.toResponse(g, guardians.countStudents(g.getId())));
    }

    @Transactional(readOnly = true)
    public GuardianResponse get(UUID guardianId) {
        Guardian guardian = resolver.require(guardianId);
        return mapper.toResponse(guardian, guardians.countStudents(guardianId));
    }

    @Transactional(readOnly = true)
    public List<StudentListItem> children(UUID guardianId) {
        resolver.require(guardianId);
        StudentViews.Names names = views.names();
        return students.findByGuardian(guardianId).stream().map(s -> views.listItem(s, null, names)).toList();
    }

    @Transactional
    public GuardianResponse update(UUID guardianId, GuardianRequest request) {
        Guardian guardian = resolver.require(guardianId);
        guardian.update(GuardianResolver.toDetails(request));
        return mapper.toResponse(guardian, guardians.countStudents(guardianId));
    }

    @Transactional
    public List<GuardianLinkResponse> link(UUID studentId, GuardianLinkRequest request) {
        Student student = access.require(studentId);
        Guardian guardian = resolver.resolve(request.guardianId(), request.guardian()).guardian();
        StudentGuardian link = student.linkGuardian(guardian, request.relationship(), request.feePayer());
        students.flush();
        if (request.primary() && !link.isPrimaryContact()) {
            makePrimary(student, link);
        }
        return views.guardians(student);
    }

    @Transactional
    public List<GuardianLinkResponse> updateLink(UUID studentId, UUID guardianId, UpdateGuardianLinkRequest request) {
        Student student = access.require(studentId);
        StudentGuardian link = student.guardianLink(guardianId).orElseThrow(() -> new BusinessRuleViolationException(
                "GUARDIAN_NOT_LINKED", "The guardian is not linked to this student."));
        link.update(request.relationship(), request.feePayer());
        if (request.primary() && !link.isPrimaryContact()) {
            makePrimary(student, link);
        } else if (Boolean.FALSE.equals(request.primaryContact()) && link.isPrimaryContact()) {
            throw new BusinessRuleViolationException("PRIMARY_CONTACT_REQUIRED",
                    "Choose another guardian as primary contact instead.");
        }
        return views.guardians(student);
    }

    @Transactional
    public List<GuardianLinkResponse> unlink(UUID studentId, UUID guardianId) {
        Student student = access.require(studentId);
        student.unlinkGuardian(guardianId);
        return views.guardians(student);
    }

    /** Creates a parent portal account (Parent role); the parent signs in with phone + SMS code. */
    @Transactional
    public GuardianResponse createPortalAccount(UUID guardianId, PortalAccountRequest request) {
        Guardian guardian = resolver.require(guardianId);
        if (guardian.getUserId() != null) {
            throw new BusinessRuleViolationException("PORTAL_ACCOUNT_EXISTS", "The guardian already has a portal account.");
        }
        String username = request == null || request.username() == null || request.username().isBlank()
                ? "p" + guardian.getPhone().replaceAll("\\D", "")
                : request.username();
        guardian.linkUserAccount(portalAccounts.createParentAccount(username, guardian.getPhone(), guardian.getEmail(),
                guardian.getFirstName(), guardian.getLastName()));
        return mapper.toResponse(guardian, guardians.countStudents(guardianId));
    }

    /** Clear the old primary contact and flush first: the unique index allows one primary per student. */
    private void makePrimary(Student student, StudentGuardian link) {
        if (student.clearPrimaryContact()) {
            students.flush();
        }
        link.makePrimary();
    }
}
