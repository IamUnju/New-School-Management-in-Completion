package com.schoolmanagement.students.infrastructure.web;

import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.students.application.dto.response.ImportReportResponse;
import com.schoolmanagement.students.application.usecase.ImportStudentsUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/students/import")
@Tag(name = "Student import")
class ImportController {

    private final ImportStudentsUseCase importer;

    ImportController(ImportStudentsUseCase importer) {
        this.importer = importer;
    }

    @GetMapping("/template")
    @PreAuthorize("hasAuthority('STUDENT_IMPORT')")
    ResponseEntity<byte[]> template() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("students-import-template.csv").build().toString())
                .body(importer.template());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('STUDENT_IMPORT')")
    @Operation(summary = "Validate (commit=false) or import (commit=true) students from Excel/CSV; all-or-nothing")
    ApiResponse<ImportReportResponse> upload(@RequestPart("file") MultipartFile file,
                                             @RequestParam(required = false) UUID academicYearId,
                                             @RequestParam(defaultValue = "false") boolean commit) throws IOException {
        try (InputStream content = file.getInputStream()) {
            return ApiResponse.of(importer.run(content, file.getOriginalFilename(), academicYearId, commit));
        }
    }
}
