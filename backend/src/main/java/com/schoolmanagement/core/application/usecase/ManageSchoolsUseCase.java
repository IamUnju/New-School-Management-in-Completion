package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.application.dto.response.SchoolResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.School;
import com.schoolmanagement.core.domain.repository.SchoolRepository;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Platform administration of schools (Super Administrator). */
@Service
public class ManageSchoolsUseCase {

    private final SchoolRepository schools;
    private final CoreMapper mapper;

    public ManageSchoolsUseCase(SchoolRepository schools, CoreMapper mapper) {
        this.schools = schools;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<SchoolResponse> search(String query, Boolean active, Pageable pageable) {
        String pattern = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        Pageable page = PageRequests.of(pageable, Set.of("name", "code", "createdAt"), Sort.by("name"));
        return PageResponse.from(schools.search(pattern, active, page), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public boolean isCodeAvailable(String code) {
        return !schools.existsByCode(School.normalizeCode(code));
    }

    @Transactional
    public SchoolResponse setActive(UUID schoolId, boolean active) {
        School school = schools.findById(schoolId).orElseThrow(() -> new ResourceNotFoundException("School", schoolId));
        if (active) {
            school.reactivate();
        } else {
            school.suspend();
        }
        return mapper.toResponse(school);
    }
}
