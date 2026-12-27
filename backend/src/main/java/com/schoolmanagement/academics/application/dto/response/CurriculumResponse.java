package com.schoolmanagement.academics.application.dto.response;

import java.util.List;
import java.util.UUID;

public record CurriculumResponse(UUID id, String code, String name, String description, List<UUID> levelIds,
                                 List<Item> subjects) {

    public record Item(UUID gradeLevelId, UUID subjectId, String subjectCode, String subjectName, boolean compulsory) {
    }
}
