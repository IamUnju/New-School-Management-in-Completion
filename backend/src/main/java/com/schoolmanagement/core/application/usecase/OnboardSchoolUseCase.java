package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.application.dto.request.OnboardSchoolRequest;
import com.schoolmanagement.core.application.dto.request.TermRequest;
import com.schoolmanagement.core.application.dto.response.OnboardSchoolResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.AcademicYear;
import com.schoolmanagement.core.domain.model.EducationLevel;
import com.schoolmanagement.core.domain.model.School;
import com.schoolmanagement.core.domain.model.SchoolSetting;
import com.schoolmanagement.core.domain.model.Stream;
import com.schoolmanagement.core.domain.repository.AcademicYearRepository;
import com.schoolmanagement.core.domain.repository.EducationLevelRepository;
import com.schoolmanagement.core.domain.repository.SchoolRepository;
import com.schoolmanagement.core.domain.repository.SchoolSettingRepository;
import com.schoolmanagement.core.domain.repository.StreamRepository;
import com.schoolmanagement.core.domain.service.TanzanianDefaults;
import com.schoolmanagement.core.events.SchoolRegisteredEvent;
import com.schoolmanagement.identity.DefaultRole;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.NewUserAccount;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Registers a new school in one transaction: the school, the Tanzanian education levels and grade
 * levels it offers, streams, default settings, the first academic year with its terms, the default
 * roles and the school administrator account. Then publishes {@link SchoolRegisteredEvent} so other
 * modules create their own per-school defaults.
 */
@Service
public class OnboardSchoolUseCase {

    private final SchoolRepository schools;
    private final EducationLevelRepository levels;
    private final StreamRepository streams;
    private final SchoolSettingRepository settings;
    private final AcademicYearRepository years;
    private final IdentityApi identity;
    private final ApplicationEventPublisher events;
    private final CoreMapper mapper;
    private final Clock clock;

    public OnboardSchoolUseCase(SchoolRepository schools, EducationLevelRepository levels, StreamRepository streams,
                                SchoolSettingRepository settings, AcademicYearRepository years, IdentityApi identity,
                                ApplicationEventPublisher events, CoreMapper mapper, Clock clock) {
        this.schools = schools;
        this.levels = levels;
        this.streams = streams;
        this.settings = settings;
        this.years = years;
        this.identity = identity;
        this.events = events;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public OnboardSchoolResponse onboard(OnboardSchoolRequest request) {
        String code = School.normalizeCode(request.schoolCode());
        if (schools.existsByCode(code)) {
            throw new BusinessRuleViolationException("SCHOOL_CODE_TAKEN", "School code " + code + " is already used.");
        }
        School school = schools.save(School.register(code, ManageSchoolProfileUseCase.toDetails(request.school()),
                request.currencyCode(), OffsetDateTime.now(clock)));
        UUID schoolId = school.getId();

        return TenantContext.callAsSchool(schoolId, () -> {
            createLevels(request.educationLevels());
            createStreams(request.streams());
            TanzanianDefaults.SETTINGS.forEach((key, valueAndType) -> settings.save(
                    new SchoolSetting(key, valueAndType[0], SchoolSetting.DataType.valueOf(valueAndType[1]))));
            if (request.academicYear() != null) {
                createFirstYear(request);
            }

            identity.provisionDefaultRoles(schoolId);
            OnboardSchoolRequest.Administrator admin = request.administrator();
            UUID adminId = identity.createUserAccount(new NewUserAccount(schoolId, admin.username(), admin.email(),
                    normalizePhone(admin.phone()), admin.password(), admin.firstName(), admin.lastName(),
                    Set.of(DefaultRole.SCHOOL_ADMINISTRATOR)));

            events.publishEvent(new SchoolRegisteredEvent(schoolId, code, Set.copyOf(request.educationLevels()),
                    clock.instant()));
            return new OnboardSchoolResponse(mapper.toResponse(school), adminId, admin.username().toLowerCase());
        });
    }

    private void createLevels(Set<String> levelCodes) {
        for (TanzanianDefaults.LevelDefinition definition : TanzanianDefaults.select(levelCodes)) {
            EducationLevel level = new EducationLevel(definition.name(), definition.code(), definition.sequence());
            definition.grades().forEach(grade -> level.addGradeLevel(grade.name(), grade.code(), grade.sequence()));
            levels.save(level);
        }
    }

    private void createStreams(List<String> names) {
        Set<String> unique = new LinkedHashSet<>(names == null || names.isEmpty() ? List.of("A") : names);
        for (String name : unique) {
            streams.save(new Stream(name, name));
        }
    }

    private void createFirstYear(OnboardSchoolRequest request) {
        AcademicYear year = AcademicYear.plan(request.academicYear().name(), request.academicYear().startDate(),
                request.academicYear().endDate());
        List<TermRequest> terms = request.terms() == null ? List.of() : request.terms();
        terms.stream().sorted(Comparator.comparingInt(TermRequest::termNumber))
                .forEach(term -> year.addTerm(term.name(), term.termNumber(), term.startDate(), term.endDate()));
        year.activate();
        years.save(year);
    }

    private static String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        try {
            return PhoneNumbers.normalize(phone);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleViolationException("PHONE_INVALID", "Enter a valid phone number for the administrator.");
        }
    }

    /** Used by the wizard to suggest a calendar: Tanzanian schools commonly run two terms per calendar year. */
    public static Map<String, Object> suggestedCalendar(int year) {
        return Map.of(
                "academicYear", Map.of("name", String.valueOf(year), "startDate", year + "-01-08", "endDate", year + "-12-05"),
                "terms", List.of(
                        Map.of("name", "Term 1", "termNumber", 1, "startDate", year + "-01-08", "endDate", year + "-06-06"),
                        Map.of("name", "Term 2", "termNumber", 2, "startDate", year + "-07-07", "endDate", year + "-12-05")));
    }
}
