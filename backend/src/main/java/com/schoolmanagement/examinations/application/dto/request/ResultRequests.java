package com.schoolmanagement.examinations.application.dto.request;

import com.schoolmanagement.examinations.domain.model.CommentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Requests of the results screens. */
public final class ResultRequests {

    private ResultRequests() {
    }

    public record RejectRequest(@NotBlank @Size(max = 1000) String reason) {
    }

    /** An empty text removes the comment. {@code subjectId} only for SUBJECT_TEACHER comments. */
    public record CommentRequest(@NotNull CommentType type, UUID subjectId, @Size(max = 1000) String text) {
    }
}
