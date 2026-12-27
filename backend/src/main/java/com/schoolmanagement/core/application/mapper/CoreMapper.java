package com.schoolmanagement.core.application.mapper;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.core.application.dto.response.AcademicYearResponse;
import com.schoolmanagement.core.application.dto.response.ClassResponse;
import com.schoolmanagement.core.application.dto.response.ClassroomResponse;
import com.schoolmanagement.core.application.dto.response.EducationLevelResponse;
import com.schoolmanagement.core.application.dto.response.GradeLevelResponse;
import com.schoolmanagement.core.application.dto.response.SchoolResponse;
import com.schoolmanagement.core.application.dto.response.SettingResponse;
import com.schoolmanagement.core.application.dto.response.StreamResponse;
import com.schoolmanagement.core.application.dto.response.TermResponse;
import com.schoolmanagement.core.domain.model.AcademicTerm;
import com.schoolmanagement.core.domain.model.AcademicYear;
import com.schoolmanagement.core.domain.model.Classroom;
import com.schoolmanagement.core.domain.model.EducationLevel;
import com.schoolmanagement.core.domain.model.GradeLevel;
import com.schoolmanagement.core.domain.model.School;
import com.schoolmanagement.core.domain.model.SchoolClass;
import com.schoolmanagement.core.domain.model.SchoolSetting;
import com.schoolmanagement.core.domain.model.Stream;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface CoreMapper {

    SchoolResponse toResponse(School school);

    AcademicYearResponse toResponse(AcademicYear year);

    TermResponse toResponse(AcademicTerm term);

    EducationLevelResponse toResponse(EducationLevel level);

    GradeLevelResponse toResponse(GradeLevel grade);

    StreamResponse toResponse(Stream stream);

    @Mapping(target = "academicYearId", source = "academicYear.id")
    @Mapping(target = "academicYearName", source = "academicYear.name")
    @Mapping(target = "gradeLevelId", source = "gradeLevel.id")
    @Mapping(target = "gradeLevelName", source = "gradeLevel.name")
    @Mapping(target = "gradeSequence", source = "gradeLevel.sequenceNumber")
    @Mapping(target = "streamId", source = "stream.id")
    @Mapping(target = "streamName", source = "stream.name")
    @Mapping(target = "classTeacherName", ignore = true)
    ClassResponse toResponse(SchoolClass schoolClass);

    ClassroomResponse toResponse(Classroom classroom);

    SettingResponse toResponse(SchoolSetting setting);

    CoreApi.SchoolSummary toSummary(School school);

    @Mapping(target = "status", expression = "java(year.getStatus().name())")
    CoreApi.AcademicYearSummary toSummary(AcademicYear year);

    @Mapping(target = "academicYearId", source = "academicYear.id")
    @Mapping(target = "academicYearName", source = "academicYear.name")
    @Mapping(target = "status", expression = "java(term.getStatus().name())")
    CoreApi.TermSummary toSummary(AcademicTerm term);

    @Mapping(target = "levelId", source = "level.id")
    @Mapping(target = "levelCode", source = "level.code")
    CoreApi.GradeLevelSummary toSummary(GradeLevel grade);

    @Mapping(target = "academicYearId", source = "academicYear.id")
    @Mapping(target = "gradeLevelId", source = "gradeLevel.id")
    @Mapping(target = "streamId", source = "stream.id")
    @Mapping(target = "status", expression = "java(schoolClass.getStatus().name())")
    CoreApi.ClassSummary toSummary(SchoolClass schoolClass);
}
