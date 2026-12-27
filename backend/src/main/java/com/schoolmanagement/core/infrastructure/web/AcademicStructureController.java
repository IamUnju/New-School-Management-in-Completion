package com.schoolmanagement.core.infrastructure.web;

import com.schoolmanagement.core.application.dto.request.ClassRequest;
import com.schoolmanagement.core.application.dto.request.ClassroomRequest;
import com.schoolmanagement.core.application.dto.request.EducationLevelRequest;
import com.schoolmanagement.core.application.dto.request.GradeLevelRequest;
import com.schoolmanagement.core.application.dto.request.StreamRequest;
import com.schoolmanagement.core.application.dto.request.UpdateClassRequest;
import com.schoolmanagement.core.application.dto.response.ClassResponse;
import com.schoolmanagement.core.application.dto.response.ClassroomResponse;
import com.schoolmanagement.core.application.dto.response.EducationLevelResponse;
import com.schoolmanagement.core.application.dto.response.StreamResponse;
import com.schoolmanagement.core.application.usecase.ManageClassesUseCase;
import com.schoolmanagement.core.application.usecase.ManageClassroomsUseCase;
import com.schoolmanagement.core.application.usecase.ManageEducationLevelsUseCase;
import com.schoolmanagement.core.application.usecase.ManageStreamsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
import java.util.UUID;

/** Education levels, grade levels, streams, classes and classrooms of the current school. */
@RestController
@RequestMapping("/api/v1/core")
@Tag(name = "Academic structure")
class AcademicStructureController {

    private final ManageEducationLevelsUseCase levels;
    private final ManageStreamsUseCase streams;
    private final ManageClassesUseCase classes;
    private final ManageClassroomsUseCase classrooms;

    AcademicStructureController(ManageEducationLevelsUseCase levels, ManageStreamsUseCase streams,
                                ManageClassesUseCase classes, ManageClassroomsUseCase classrooms) {
        this.levels = levels;
        this.streams = streams;
        this.classes = classes;
        this.classrooms = classrooms;
    }

    // ---- education & grade levels
    @GetMapping("/education-levels")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_VIEW')")
    ApiResponse<List<EducationLevelResponse>> levels() {
        return ApiResponse.of(levels.list());
    }

    @PostMapping("/education-levels")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<EducationLevelResponse> createLevel(@Valid @RequestBody EducationLevelRequest request) {
        return ApiResponse.of(levels.create(request));
    }

    @PutMapping("/education-levels/{id}")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<EducationLevelResponse> updateLevel(@PathVariable UUID id, @Valid @RequestBody EducationLevelRequest request) {
        return ApiResponse.of(levels.update(id, request));
    }

    @PostMapping("/education-levels/{id}/grade-levels")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<EducationLevelResponse> addGrade(@PathVariable UUID id, @Valid @RequestBody GradeLevelRequest request) {
        return ApiResponse.of(levels.addGradeLevel(id, request));
    }

    @PutMapping("/grade-levels/{id}")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<EducationLevelResponse> updateGrade(@PathVariable UUID id, @Valid @RequestBody GradeLevelRequest request) {
        return ApiResponse.of(levels.updateGradeLevel(id, request));
    }

    // ---- streams
    @GetMapping("/streams")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_VIEW')")
    ApiResponse<List<StreamResponse>> streams() {
        return ApiResponse.of(streams.list());
    }

    @PostMapping("/streams")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<StreamResponse> createStream(@Valid @RequestBody StreamRequest request) {
        return ApiResponse.of(streams.create(request));
    }

    @PutMapping("/streams/{id}")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<StreamResponse> updateStream(@PathVariable UUID id, @Valid @RequestBody StreamRequest request) {
        return ApiResponse.of(streams.update(id, request));
    }

    @DeleteMapping("/streams/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    void deleteStream(@PathVariable UUID id) {
        streams.delete(id);
    }

    // ---- classes
    @GetMapping("/classes")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_VIEW')")
    ApiResponse<List<ClassResponse>> classes(@RequestParam(required = false) UUID academicYearId,
                                             @RequestParam(required = false) UUID gradeLevelId) {
        return ApiResponse.of(classes.list(academicYearId, gradeLevelId));
    }

    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<ClassResponse> createClass(@Valid @RequestBody ClassRequest request) {
        return ApiResponse.of(classes.create(request));
    }

    record GenerateClassesRequest(@NotNull UUID academicYearId, List<UUID> gradeLevelIds, List<UUID> streamIds) {
    }

    @PostMapping("/classes/generate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    @Operation(summary = "Create every missing grade × stream class for a year")
    ApiResponse<List<ClassResponse>> generate(@Valid @RequestBody GenerateClassesRequest request) {
        return ApiResponse.of(classes.generateForYear(request.academicYearId(), request.gradeLevelIds(), request.streamIds()));
    }

    @PutMapping("/classes/{id}")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<ClassResponse> updateClass(@PathVariable UUID id, @Valid @RequestBody UpdateClassRequest request) {
        return ApiResponse.of(classes.update(id, request));
    }

    // ---- classrooms
    @GetMapping("/classrooms")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_VIEW')")
    ApiResponse<List<ClassroomResponse>> classrooms() {
        return ApiResponse.of(classrooms.list());
    }

    @PostMapping("/classrooms")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<ClassroomResponse> createClassroom(@Valid @RequestBody ClassroomRequest request) {
        return ApiResponse.of(classrooms.create(request));
    }

    @PutMapping("/classrooms/{id}")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<ClassroomResponse> updateClassroom(@PathVariable UUID id, @Valid @RequestBody ClassroomRequest request) {
        return ApiResponse.of(classrooms.update(id, request));
    }

    @DeleteMapping("/classrooms/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    void deleteClassroom(@PathVariable UUID id) {
        classrooms.delete(id);
    }
}
