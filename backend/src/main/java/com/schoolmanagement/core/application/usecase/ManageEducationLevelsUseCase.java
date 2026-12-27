package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.application.dto.request.EducationLevelRequest;
import com.schoolmanagement.core.application.dto.request.GradeLevelRequest;
import com.schoolmanagement.core.application.dto.response.EducationLevelResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.EducationLevel;
import com.schoolmanagement.core.domain.model.GradeLevel;
import com.schoolmanagement.core.domain.repository.EducationLevelRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Education levels and grade levels. Grade codes (used in examination numbers) and sequence numbers
 * (promotion order) must be unique across the whole school.
 */
@Service
public class ManageEducationLevelsUseCase {

    private final EducationLevelRepository levels;
    private final CoreMapper mapper;

    public ManageEducationLevelsUseCase(EducationLevelRepository levels, CoreMapper mapper) {
        this.levels = levels;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<EducationLevelResponse> list() {
        return levels.findAllByOrderBySequenceNumberAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public EducationLevelResponse create(EducationLevelRequest request) {
        if (levels.existsByCode(request.code().trim().toUpperCase(Locale.ROOT))) {
            throw new BusinessRuleViolationException("LEVEL_EXISTS", "An education level with this code already exists.");
        }
        return mapper.toResponse(levels.save(new EducationLevel(request.name(), request.code(), request.sequenceNumber())));
    }

    @Transactional
    public EducationLevelResponse update(UUID levelId, EducationLevelRequest request) {
        EducationLevel level = levels.findWithGrades(levelId)
                .orElseThrow(() -> new ResourceNotFoundException("Education level", levelId));
        level.update(request.name(), request.sequenceNumber());
        return mapper.toResponse(level);
    }

    @Transactional
    public EducationLevelResponse addGradeLevel(UUID levelId, GradeLevelRequest request) {
        EducationLevel level = levels.findWithGrades(levelId)
                .orElseThrow(() -> new ResourceNotFoundException("Education level", levelId));
        checkUnique(null, request);
        level.addGradeLevel(request.name(), request.code(), request.sequenceNumber());
        levels.flush();
        return mapper.toResponse(level);
    }

    @Transactional
    public EducationLevelResponse updateGradeLevel(UUID gradeLevelId, GradeLevelRequest request) {
        EducationLevel level = levels.findByGradeLevelId(gradeLevelId)
                .orElseThrow(() -> new ResourceNotFoundException("Grade level", gradeLevelId));
        GradeLevel grade = level.getGradeLevels().stream().filter(g -> g.getId().equals(gradeLevelId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Grade level", gradeLevelId));
        checkUnique(gradeLevelId, request);
        grade.update(request.name(), request.code(), request.sequenceNumber());
        return mapper.toResponse(level);
    }

    private void checkUnique(UUID self, GradeLevelRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        for (GradeLevel other : levels.findAllGradeLevelsOrdered()) {
            if (other.getId().equals(self)) {
                continue;
            }
            if (other.getCode().equals(code)) {
                throw new BusinessRuleViolationException("GRADE_CODE_TAKEN", "Grade code " + code + " is already used.");
            }
            if (other.getSequenceNumber() == request.sequenceNumber()) {
                throw new BusinessRuleViolationException("GRADE_SEQUENCE_TAKEN",
                        "Sequence " + request.sequenceNumber() + " is already used by " + other.getName() + ".");
            }
        }
    }
}
