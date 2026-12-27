package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.request.CurriculumRequest;
import com.schoolmanagement.academics.application.dto.request.CurriculumSubjectRequest;
import com.schoolmanagement.academics.application.dto.response.CurriculumResponse;
import com.schoolmanagement.academics.application.mapper.AcademicsMapper;
import com.schoolmanagement.academics.domain.model.Curriculum;
import com.schoolmanagement.academics.domain.model.CurriculumLevel;
import com.schoolmanagement.academics.domain.model.Subject;
import com.schoolmanagement.academics.domain.repository.CurriculumRepository;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Curriculums, the levels they cover and the subjects of each grade level (compulsory or elective). */
@Service
public class ManageCurriculumUseCase {

    private final CurriculumRepository curriculums;
    private final ManageSubjectsUseCase subjects;
    private final AcademicContext context;
    private final AcademicsMapper mapper;

    public ManageCurriculumUseCase(CurriculumRepository curriculums, ManageSubjectsUseCase subjects,
                                   AcademicContext context, AcademicsMapper mapper) {
        this.curriculums = curriculums;
        this.subjects = subjects;
        this.context = context;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<CurriculumResponse> list() {
        return curriculums.findAllByOrderByNameAsc().stream()
                .map(c -> mapper.toResponse(curriculums.findDetailed(c.getId()).orElseThrow())).toList();
    }

    @Transactional(readOnly = true)
    public CurriculumResponse get(UUID id) {
        return mapper.toResponse(require(id));
    }

    @Transactional
    public CurriculumResponse create(CurriculumRequest request) {
        Curriculum probe = new Curriculum(request.code(), request.name(), request.description());
        if (curriculums.existsByCode(probe.getCode())) {
            throw new BusinessRuleViolationException("CURRICULUM_EXISTS", "Curriculum code " + probe.getCode() + " is already used.");
        }
        applyLevels(probe, request.levelIds());
        return mapper.toResponse(curriculums.save(probe));
    }

    @Transactional
    public CurriculumResponse update(UUID id, CurriculumRequest request) {
        Curriculum curriculum = require(id);
        String oldCode = curriculum.getCode();
        curriculum.update(request.code(), request.name(), request.description());
        if (!oldCode.equals(curriculum.getCode()) && curriculums.existsByCode(curriculum.getCode())) {
            throw new BusinessRuleViolationException("CURRICULUM_EXISTS", "Curriculum code " + curriculum.getCode() + " is already used.");
        }
        if (request.levelIds() != null) {
            List<UUID> removed = curriculum.getLevels().stream().map(CurriculumLevel::getLevelId)
                    .filter(level -> !request.levelIds().contains(level)).toList();
            removed.forEach(level -> {
                Set<UUID> gradesOfLevel = context.grades().stream().filter(g -> g.levelId().equals(level))
                        .map(CoreApi.GradeLevelSummary::id).collect(java.util.stream.Collectors.toSet());
                curriculum.getSubjects().removeIf(cs -> gradesOfLevel.contains(cs.getGradeLevelId()));
                curriculum.removeLevel(level);
            });
            applyLevels(curriculum, request.levelIds());
        }
        return mapper.toResponse(curriculum);
    }

    @Transactional
    public CurriculumResponse putSubject(UUID id, CurriculumSubjectRequest request) {
        Curriculum curriculum = require(id);
        CoreApi.GradeLevelSummary grade = context.requireGrade(request.gradeLevelId());
        Subject subject = subjects.require(request.subjectId());
        curriculum.putSubject(grade.id(), grade.levelId(), subject, request.compulsory());
        return mapper.toResponse(curriculum);
    }

    @Transactional
    public CurriculumResponse removeSubject(UUID id, UUID gradeLevelId, UUID subjectId) {
        Curriculum curriculum = require(id);
        curriculum.removeSubject(gradeLevelId, subjects.require(subjectId));
        return mapper.toResponse(curriculum);
    }

    private void applyLevels(Curriculum curriculum, Set<UUID> levelIds) {
        if (levelIds == null) {
            return;
        }
        Set<UUID> known = context.levelCodes().keySet();
        for (UUID level : levelIds) {
            if (!known.contains(level)) {
                throw new ResourceNotFoundException("Education level", level);
            }
            curriculum.addLevel(level);
        }
    }

    Curriculum require(UUID id) {
        return curriculums.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Curriculum", id));
    }
}
