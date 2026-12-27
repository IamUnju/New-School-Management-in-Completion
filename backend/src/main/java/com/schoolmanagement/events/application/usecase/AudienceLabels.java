package com.schoolmanagement.events.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.events.application.dto.EventDtos;
import com.schoolmanagement.events.domain.model.Audience;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.springframework.stereotype.Component;

import java.util.List;

/** Converts audience DTOs to value objects (checking the class or grade level exists) and labels them for display. */
@Component
class AudienceLabels {

    private final CoreApi core;

    AudienceLabels(CoreApi core) {
        this.core = core;
    }

    List<Audience> toAudiences(List<EventDtos.AudienceDto> dtos) {
        return dtos.stream().map(d -> {
            Audience a = new Audience(d.type(), d.classId(), d.gradeLevelId());
            if (a.classId() != null && core.findClass(a.classId()).isEmpty()) {
                throw new BusinessRuleViolationException("AUDIENCE_CLASS", "The class does not exist.");
            }
            if (a.gradeLevelId() != null && core.findGradeLevel(a.gradeLevelId()).isEmpty()) {
                throw new BusinessRuleViolationException("AUDIENCE_GRADE", "The grade level does not exist.");
            }
            return a;
        }).toList();
    }

    List<EventDtos.AudienceDto> toDtos(List<Audience> audiences) {
        return audiences.stream().map(a -> new EventDtos.AudienceDto(a.type(), a.classId(), a.gradeLevelId(), label(a))).toList();
    }

    String label(Audience a) {
        return switch (a.type()) {
            case CLASS -> core.findClass(a.classId()).map(CoreApi.ClassSummary::name).orElse("Class");
            case GRADE_LEVEL -> core.findGradeLevel(a.gradeLevelId()).map(CoreApi.GradeLevelSummary::name).orElse("Grade level");
            default -> a.type().name();
        };
    }
}
