package com.schoolmanagement.academics.application.mapper;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.academics.application.dto.response.CalendarResponse;
import com.schoolmanagement.academics.application.dto.response.CombinationResponse;
import com.schoolmanagement.academics.application.dto.response.CurriculumResponse;
import com.schoolmanagement.academics.application.dto.response.SubjectResponse;
import com.schoolmanagement.academics.domain.model.AcademicCalendar;
import com.schoolmanagement.academics.domain.model.AcademicCalendarItem;
import com.schoolmanagement.academics.domain.model.ClassSubject;
import com.schoolmanagement.academics.domain.model.CombinationSubject;
import com.schoolmanagement.academics.domain.model.Curriculum;
import com.schoolmanagement.academics.domain.model.CurriculumLevel;
import com.schoolmanagement.academics.domain.model.CurriculumSubject;
import com.schoolmanagement.academics.domain.model.Subject;
import com.schoolmanagement.academics.domain.model.SubjectCombination;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.UUID;

@Mapper
public interface AcademicsMapper {

    SubjectResponse toResponse(Subject subject);

    @Mapping(target = "levelIds", source = "levels")
    CurriculumResponse toResponse(Curriculum curriculum);

    default UUID levelId(CurriculumLevel level) {
        return level.getLevelId();
    }

    @Mapping(target = "subjectId", source = "subject.id")
    @Mapping(target = "subjectCode", source = "subject.code")
    @Mapping(target = "subjectName", source = "subject.name")
    CurriculumResponse.Item toItem(CurriculumSubject subject);

    CombinationResponse toResponse(SubjectCombination combination);

    @Mapping(target = "subjectId", source = "subject.id")
    @Mapping(target = "subjectCode", source = "subject.code")
    @Mapping(target = "subjectName", source = "subject.name")
    CombinationResponse.Item toItem(CombinationSubject subject);

    CalendarResponse toResponse(AcademicCalendar calendar);

    CalendarResponse.Item toItem(AcademicCalendarItem item);

    AcademicsApi.SubjectSummary toSummary(Subject subject);

    @Mapping(target = "subjectId", source = "subject.id")
    @Mapping(target = "subjectCode", source = "subject.code")
    @Mapping(target = "subjectName", source = "subject.name")
    @Mapping(target = "subjectCategory", source = "subject.category")
    AcademicsApi.ClassSubjectSummary toSummary(ClassSubject classSubject);
}
