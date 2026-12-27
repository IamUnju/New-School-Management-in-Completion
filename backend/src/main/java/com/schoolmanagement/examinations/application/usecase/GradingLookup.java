package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.domain.model.GradingSystem;
import com.schoolmanagement.examinations.domain.repository.GradingSystemRepository;
import com.schoolmanagement.examinations.domain.service.GradingScheme;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Finds the grading rules that apply to a class (class → grade level → education level → active grading system). */
@Component
public class GradingLookup {

    private final GradingSystemRepository systems;
    private final CoreApi core;

    public GradingLookup(GradingSystemRepository systems, CoreApi core) {
        this.systems = systems;
        this.core = core;
    }

    /** Active grading systems by education level id. */
    public Map<UUID, GradingSystem> byLevel() {
        Map<UUID, GradingSystem> map = new HashMap<>();
        systems.findActive().forEach(s -> map.put(s.getLevelId(), s));
        return map;
    }

    /** Education level id of each grade level. */
    public Map<UUID, UUID> levelOfGrade() {
        Map<UUID, UUID> map = new HashMap<>();
        core.gradeLevelsInOrder().forEach(g -> map.put(g.id(), g.levelId()));
        return map;
    }

    public Optional<GradingScheme> schemeForClass(UUID classId) {
        return core.findClass(classId)
                .flatMap(c -> core.findGradeLevel(c.gradeLevelId()))
                .flatMap(g -> Optional.ofNullable(byLevel().get(g.levelId())))
                .map(GradingSystem::scheme);
    }
}
