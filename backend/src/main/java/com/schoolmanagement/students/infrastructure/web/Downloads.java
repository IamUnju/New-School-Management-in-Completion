package com.schoolmanagement.students.infrastructure.web;

import com.schoolmanagement.students.application.usecase.ManageStudentFilesUseCase;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Web helpers for uploads and file downloads. */
final class Downloads {

    private Downloads() {
    }

    static ManageStudentFilesUseCase.IncomingFile incoming(MultipartFile file) {
        try {
            return new ManageStudentFilesUseCase.IncomingFile(file.getOriginalFilename(), file.getContentType(),
                    file.getSize(), file.getInputStream());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static ResponseEntity<InputStreamResource> inline(ManageStudentFilesUseCase.FileDownload file) {
        return respond(file, ContentDisposition.inline());
    }

    static ResponseEntity<InputStreamResource> attachment(ManageStudentFilesUseCase.FileDownload file) {
        return respond(file, ContentDisposition.attachment());
    }

    private static ResponseEntity<InputStreamResource> respond(ManageStudentFilesUseCase.FileDownload file,
                                                               ContentDisposition.Builder disposition) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        disposition.filename(file.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .body(new InputStreamResource(file.content()));
    }
}
