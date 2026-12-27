package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.request.CombinationRequest;
import com.schoolmanagement.academics.application.dto.response.CombinationResponse;
import com.schoolmanagement.academics.application.mapper.AcademicsMapper;
import com.schoolmanagement.academics.domain.model.CombinationSubjectType;
import com.schoolmanagement.academics.domain.model.Subject;
import com.schoolmanagement.academics.domain.model.SubjectCombination;
import com.schoolmanagement.academics.domain.repository.SubjectCombinationRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ManageCombinationsUseCase {

    private final SubjectCombinationRepository combinations;
    private final ManageSubjectsUseCase subjects;
    private final AcademicContext context;
    private final AcademicsMapper mapper;

    public ManageCombinationsUseCase(SubjectCombinationRepository combinations, ManageSubjectsUseCase subjects,
                                     AcademicContext context, AcademicsMapper mapper) {
        this.combinations = combinations;
        this.subjects = subjects;
        this.context = context;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<CombinationResponse> list() {
        return combinations.findAllByOrderByCodeAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public CombinationResponse create(CombinationRequest request) {
        requireLevel(request.levelId());
        SubjectCombination combination = new SubjectCombination(request.code(), request.name(), request.levelId());
        if (combinations.existsByCode(combination.getCode())) {
            throw new BusinessRuleViolationException("COMBINATION_EXISTS", "Combination " + combination.getCode() + " already exists.");
        }
        combination.replaceSubjects(subjectsOf(request));
        return mapper.toResponse(combinations.save(combination));
    }

    @Transactional
    public CombinationResponse update(UUID id, CombinationRequest request) {
        SubjectCombination combination = require(id);
        String oldCode = combination.getCode();
        combination.update(request.code(), request.name());
        if (!oldCode.equals(combination.getCode()) && combinations.existsByCode(combination.getCode())) {
            throw new BusinessRuleViolationException("COMBINATION_EXISTS", "Combination " + combination.getCode() + " already exists.");
        }
        combination.replaceSubjects(subjectsOf(request));
        return mapper.toResponse(combination);
    }

    @Transactional
    public void delete(UUID id) {
        combinations.delete(require(id));
        combinations.flush();
    }

    SubjectCombination require(UUID id) {
        return combinations.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Combination", id));
    }

    private Map<Subject, CombinationSubjectType> subjectsOf(CombinationRequest request) {
        Map<Subject, CombinationSubjectType> chosen = new LinkedHashMap<>();
        for (CombinationRequest.Item item : request.subjects()) {
            if (chosen.put(subjects.require(item.subjectId()), item.type()) != null) {
                throw new BusinessRuleViolationException("COMBINATION_DUPLICATE", "A subject is listed twice.");
            }
        }
        return chosen;
    }

    private void requireLevel(UUID levelId) {
        if (!context.levelCodes().containsKey(levelId)) {
            throw new ResourceNotFoundException("Education level", levelId);
        }
    }
}
