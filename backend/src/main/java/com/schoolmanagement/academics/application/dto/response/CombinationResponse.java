package com.schoolmanagement.academics.application.dto.response;

import java.util.List;
import java.util.UUID;

public record CombinationResponse(UUID id, String code, String name, UUID levelId, List<Item> subjects) {

    public record Item(UUID subjectId, String subjectCode, String subjectName, String type) {
    }
}
