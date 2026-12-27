package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.application.dto.request.SchoolDetailsRequest;
import com.schoolmanagement.core.application.dto.request.SettingRequest;
import com.schoolmanagement.core.application.dto.response.SchoolResponse;
import com.schoolmanagement.core.application.dto.response.SettingResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.School;
import com.schoolmanagement.core.domain.model.SchoolSetting;
import com.schoolmanagement.core.domain.repository.SchoolRepository;
import com.schoolmanagement.core.domain.repository.SchoolSettingRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** The current school's profile and settings. */
@Service
public class ManageSchoolProfileUseCase {

    private final SchoolRepository schools;
    private final SchoolSettingRepository settings;
    private final CoreMapper mapper;

    public ManageSchoolProfileUseCase(SchoolRepository schools, SchoolSettingRepository settings, CoreMapper mapper) {
        this.schools = schools;
        this.settings = settings;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public SchoolResponse current() {
        return mapper.toResponse(currentSchool());
    }

    @Transactional
    public SchoolResponse update(SchoolDetailsRequest request) {
        School school = currentSchool();
        school.update(toDetails(request));
        return mapper.toResponse(school);
    }

    @Transactional(readOnly = true)
    public List<SettingResponse> settings() {
        return settings.findAllByOrderByKeyAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public List<SettingResponse> upsertSettings(List<SettingRequest> requests) {
        for (SettingRequest request : requests) {
            settings.findByKey(request.key()).ifPresentOrElse(
                    existing -> existing.change(request.value(), request.dataType() == null ? existing.getDataType() : request.dataType()),
                    () -> settings.save(new SchoolSetting(request.key(), request.value(), request.dataType())));
        }
        return settings();
    }

    private School currentSchool() {
        UUID schoolId = TenantContext.requireSchoolId();
        return schools.findById(schoolId).orElseThrow(() -> new ResourceNotFoundException("School", schoolId));
    }

    static School.SchoolDetails toDetails(SchoolDetailsRequest request) {
        String phone = null;
        if (request.phone() != null && !request.phone().isBlank()) {
            try {
                phone = PhoneNumbers.normalize(request.phone());
            } catch (IllegalArgumentException e) {
                throw new BusinessRuleViolationException("PHONE_INVALID", "Enter a valid school phone number.");
            }
        }
        return new School.SchoolDetails(request.name(), request.registrationNumber(), request.schoolType(),
                request.email(), phone, request.address());
    }
}
