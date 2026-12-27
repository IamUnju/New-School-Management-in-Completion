package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.response.SetupResultResponse;
import com.schoolmanagement.academics.domain.model.CombinationSubjectType;
import com.schoolmanagement.academics.domain.model.Curriculum;
import com.schoolmanagement.academics.domain.model.Subject;
import com.schoolmanagement.academics.domain.model.SubjectCombination;
import com.schoolmanagement.academics.domain.repository.CurriculumRepository;
import com.schoolmanagement.academics.domain.repository.SubjectCombinationRepository;
import com.schoolmanagement.academics.domain.repository.SubjectRepository;
import com.schoolmanagement.academics.domain.service.TanzanianCurriculum;
import com.schoolmanagement.core.CoreApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Creates the Tanzanian default subjects, the national curriculum (subjects per grade level) and the A-Level
 * combinations for the levels the school offers. Idempotent: existing subjects, curriculum entries and
 * combinations are left as the school edited them.
 */
@Service
public class SetupAcademicDefaultsUseCase {

    private final SubjectRepository subjects;
    private final CurriculumRepository curriculums;
    private final SubjectCombinationRepository combinations;
    private final AcademicContext context;

    public SetupAcademicDefaultsUseCase(SubjectRepository subjects, CurriculumRepository curriculums,
                                        SubjectCombinationRepository combinations, AcademicContext context) {
        this.subjects = subjects;
        this.curriculums = curriculums;
        this.combinations = combinations;
        this.context = context;
    }

    @Transactional
    public SetupResultResponse apply() {
        List<CoreApi.GradeLevelSummary> grades = context.grades();
        Map<String, UUID> levelIdByCode = new LinkedHashMap<>();
        grades.forEach(g -> levelIdByCode.putIfAbsent(g.levelCode(), g.levelId()));

        // subjects taught in the offered levels
        int subjectsCreated = 0;
        Map<String, Subject> byCode = new HashMap<>();
        subjects.findAll().forEach(s -> byCode.put(s.getCode(), s));
        for (TanzanianCurriculum.SubjectDefinition def : TanzanianCurriculum.SUBJECTS) {
            if (def.levels().stream().noneMatch(levelIdByCode::containsKey) || byCode.containsKey(def.code())) {
                continue;
            }
            byCode.put(def.code(), subjects.save(new Subject(def.code(), def.name(), def.category(), null)));
            subjectsCreated++;
        }

        // the national curriculum with every grade's subjects
        Curriculum curriculum = curriculums.findByCode(TanzanianCurriculum.CURRICULUM_CODE)
                .flatMap(c -> curriculums.findDetailed(c.getId()))
                .orElseGet(() -> curriculums.save(new Curriculum(TanzanianCurriculum.CURRICULUM_CODE,
                        TanzanianCurriculum.CURRICULUM_NAME, "Default subjects per grade level; edit as needed.")));
        int curriculumCreated = 0;
        for (CoreApi.GradeLevelSummary grade : grades) {
            curriculum.addLevel(grade.levelId());
            for (Map.Entry<TanzanianCurriculum.SubjectDefinition, Boolean> entry
                    : TanzanianCurriculum.subjectsOfLevel(grade.levelCode()).entrySet()) {
                Subject subject = byCode.get(entry.getKey().code());
                if (subject != null && curriculum.subjectFor(grade.id(), subject).isEmpty()) {
                    curriculum.putSubject(grade.id(), grade.levelId(), subject, entry.getValue());
                    curriculumCreated++;
                }
            }
        }

        // A-Level combinations
        int combinationsCreated = 0;
        UUID aLevel = levelIdByCode.get("A_LEVEL");
        if (aLevel != null) {
            for (TanzanianCurriculum.CombinationDefinition def : TanzanianCurriculum.COMBINATIONS) {
                if (combinations.existsByCode(def.code())) {
                    continue;
                }
                Map<Subject, CombinationSubjectType> chosen = new LinkedHashMap<>();
                def.subjects().forEach((code, type) -> {
                    Subject subject = byCode.get(code);
                    if (subject != null) {
                        chosen.put(subject, type);
                    }
                });
                SubjectCombination combination = new SubjectCombination(def.code(), def.name(), aLevel);
                combination.replaceSubjects(chosen);
                combinations.save(combination);
                combinationsCreated++;
            }
        }
        return new SetupResultResponse(subjectsCreated, curriculumCreated, combinationsCreated);
    }
}
