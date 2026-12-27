package com.schoolmanagement.timetable.infrastructure.web;

import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.timetable.application.dto.request.EntryRequest;
import com.schoolmanagement.timetable.application.dto.request.ExceptionRequest;
import com.schoolmanagement.timetable.application.dto.request.GenerateTimetableRequest;
import com.schoolmanagement.timetable.application.dto.request.MoveEntryRequest;
import com.schoolmanagement.timetable.application.dto.request.PeriodRequest;
import com.schoolmanagement.timetable.application.dto.request.RoomAvailabilityRequest;
import com.schoolmanagement.timetable.application.dto.response.ExceptionResponse;
import com.schoolmanagement.timetable.application.dto.response.GenerationJobResponse;
import com.schoolmanagement.timetable.application.dto.response.PeriodResponse;
import com.schoolmanagement.timetable.application.dto.response.RoomAvailabilityResponse;
import com.schoolmanagement.timetable.application.dto.response.TimetableGridResponse;
import com.schoolmanagement.timetable.application.dto.response.VersionResponse;
import com.schoolmanagement.timetable.application.usecase.EditTimetableUseCase;
import com.schoolmanagement.timetable.application.usecase.GenerateTimetableUseCase;
import com.schoolmanagement.timetable.application.usecase.ManagePeriodsUseCase;
import com.schoolmanagement.timetable.application.usecase.ManageVersionsUseCase;
import com.schoolmanagement.timetable.application.usecase.RoomAvailabilityUseCase;
import com.schoolmanagement.timetable.application.usecase.TimetableExceptionsUseCase;
import com.schoolmanagement.timetable.application.usecase.TimetableViewUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/timetable")
@Tag(name = "Timetable")
class TimetableController {

    private static final String VIEW = "hasAuthority('TIMETABLE_VIEW')";
    private static final String MANAGE = "hasAuthority('TIMETABLE_MANAGE')";

    private final ManagePeriodsUseCase periods;
    private final GenerateTimetableUseCase generation;
    private final ManageVersionsUseCase versions;
    private final TimetableViewUseCase views;
    private final EditTimetableUseCase edits;
    private final TimetableExceptionsUseCase exceptions;
    private final RoomAvailabilityUseCase rooms;

    TimetableController(ManagePeriodsUseCase periods, GenerateTimetableUseCase generation, ManageVersionsUseCase versions,
                        TimetableViewUseCase views, EditTimetableUseCase edits, TimetableExceptionsUseCase exceptions,
                        RoomAvailabilityUseCase rooms) {
        this.periods = periods;
        this.generation = generation;
        this.versions = versions;
        this.views = views;
        this.edits = edits;
        this.exceptions = exceptions;
        this.rooms = rooms;
    }

    // ---- periods
    @GetMapping("/periods")
    @PreAuthorize(VIEW)
    ApiResponse<List<PeriodResponse>> periods() {
        return ApiResponse.of(periods.list());
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<PeriodResponse> createPeriod(@Valid @RequestBody PeriodRequest request) {
        return ApiResponse.of(periods.create(request));
    }

    @PostMapping("/periods/defaults")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    @Operation(summary = "Create the standard school day (8 periods with breaks; shorter pre-primary day)")
    ApiResponse<List<PeriodResponse>> defaultPeriods() {
        return ApiResponse.of(periods.createDefaults());
    }

    @PutMapping("/periods/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<PeriodResponse> updatePeriod(@PathVariable UUID id, @Valid @RequestBody PeriodRequest request) {
        return ApiResponse.of(periods.update(id, request));
    }

    @DeleteMapping("/periods/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deletePeriod(@PathVariable UUID id) {
        periods.delete(id);
    }

    // ---- room availability
    @GetMapping("/room-availability/{classroomId}")
    @PreAuthorize(VIEW)
    ApiResponse<RoomAvailabilityResponse> availability(@PathVariable UUID classroomId) {
        return ApiResponse.of(rooms.get(classroomId));
    }

    @PutMapping("/room-availability/{classroomId}")
    @PreAuthorize(MANAGE)
    ApiResponse<RoomAvailabilityResponse> setAvailability(@PathVariable UUID classroomId,
                                                          @Valid @RequestBody RoomAvailabilityRequest request) {
        return ApiResponse.of(rooms.replace(classroomId, request));
    }

    // ---- generation
    @PostMapping("/versions/generate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize(MANAGE)
    @Operation(summary = "Start generating a draft timetable in the background; poll the job for progress")
    ApiResponse<GenerationJobResponse> generate(@Valid @RequestBody GenerateTimetableRequest request) {
        return ApiResponse.of(generation.start(request));
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize(MANAGE)
    ApiResponse<GenerationJobResponse> job(@PathVariable UUID jobId) {
        return ApiResponse.of(generation.status(jobId));
    }

    @PostMapping("/jobs/{jobId}/stop")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Stop early and keep the best timetable found so far")
    ApiResponse<GenerationJobResponse> stop(@PathVariable UUID jobId) {
        return ApiResponse.of(generation.stop(jobId));
    }

    // ---- versions
    @GetMapping("/versions")
    @PreAuthorize(VIEW)
    ApiResponse<List<VersionResponse>> versions(@RequestParam(required = false) UUID academicYearId) {
        return ApiResponse.of(versions.list(academicYearId));
    }

    @GetMapping("/versions/{id}")
    @PreAuthorize(VIEW)
    ApiResponse<VersionResponse> version(@PathVariable UUID id) {
        return ApiResponse.of(versions.get(id));
    }

    record RenameRequest(@NotBlank @Size(max = 100) String name) {
    }

    @PutMapping("/versions/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<VersionResponse> rename(@PathVariable UUID id, @Valid @RequestBody RenameRequest request) {
        return ApiResponse.of(versions.rename(id, request.name()));
    }

    @DeleteMapping("/versions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteVersion(@PathVariable UUID id) {
        versions.delete(id);
    }

    @PostMapping("/versions/{id}/publish")
    @PreAuthorize("hasAuthority('TIMETABLE_PUBLISH')")
    @Operation(summary = "Publish a draft (the previously published timetable of the term is archived)")
    ApiResponse<VersionResponse> publish(@PathVariable UUID id) {
        return ApiResponse.of(versions.publish(id));
    }

    // ---- views
    @GetMapping("/versions/{id}/grid")
    @PreAuthorize(VIEW)
    @Operation(summary = "Weekly grid for one class, teacher (employee id) or room")
    ApiResponse<TimetableGridResponse> grid(@PathVariable UUID id, @RequestParam TimetableViewUseCase.View view,
                                            @RequestParam UUID targetId) {
        return ApiResponse.of(views.grid(id, view, targetId));
    }

    @GetMapping(value = "/versions/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize(VIEW)
    ResponseEntity<byte[]> pdf(@PathVariable UUID id, @RequestParam TimetableViewUseCase.View view, @RequestParam UUID targetId) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("timetable-" + view.name().toLowerCase() + ".pdf").build().toString())
                .body(views.pdf(id, view, targetId));
    }

    @GetMapping("/my")
    @PreAuthorize(VIEW)
    @Operation(summary = "The signed-in teacher's published timetable for the current term")
    ApiResponse<TimetableGridResponse> mine() {
        return ApiResponse.of(views.mine());
    }

    // ---- manual edits (drafts)
    @PostMapping("/versions/{id}/entries")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<TimetableGridResponse> addEntry(@PathVariable UUID id, @Valid @RequestBody EntryRequest request) {
        return ApiResponse.of(edits.add(id, request));
    }

    @PutMapping("/entries/{entryId}")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Move a lesson (clash-checked)")
    ApiResponse<TimetableGridResponse> moveEntry(@PathVariable UUID entryId, @Valid @RequestBody MoveEntryRequest request) {
        return ApiResponse.of(edits.move(entryId, request));
    }

    @DeleteMapping("/entries/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteEntry(@PathVariable UUID entryId) {
        edits.delete(entryId);
    }

    // ---- exceptions (published)
    @GetMapping("/exceptions")
    @PreAuthorize(VIEW)
    ApiResponse<List<ExceptionResponse>> exceptions(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.of(exceptions.onDate(date));
    }

    @PostMapping("/entries/{entryId}/exceptions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    @Operation(summary = "Record that a lesson's teacher is absent on a date, with an optional replacement teacher")
    ApiResponse<ExceptionResponse> createException(@PathVariable UUID entryId, @Valid @RequestBody ExceptionRequest request) {
        return ApiResponse.of(exceptions.create(entryId, request));
    }

    @DeleteMapping("/exceptions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteException(@PathVariable UUID id) {
        exceptions.delete(id);
    }
}
