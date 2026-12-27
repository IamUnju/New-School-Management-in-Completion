package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.request.SubjectRequest;
import com.schoolmanagement.academics.application.dto.response.SubjectResponse;
import com.schoolmanagement.academics.application.mapper.AcademicsMapper;
import com.schoolmanagement.academics.domain.model.Subject;
import com.schoolmanagement.academics.domain.repository.SubjectRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ManageSubjectsUseCase {

    private final SubjectRepository subjects;
    private final AcademicsMapper mapper;

    public ManageSubjectsUseCase(SubjectRepository subjects, AcademicsMapper mapper) {
        this.subjects = subjects;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<SubjectResponse> list() {
        return subjects.findAllByOrderByNameAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public SubjectResponse create(SubjectRequest request) {
        String code = Subject.normalizeCode(request.code());
        if (subjects.existsByCode(code)) {
            throw new BusinessRuleViolationException("SUBJECT_EXISTS", "Subject code " + code + " is already used.");
        }
        Subject subject = new Subject(code, request.name(), request.category(), request.description());
        if (Boolean.FALSE.equals(request.active())) {
            subject.setActive(false);
        }
        return mapper.toResponse(subjects.save(subject));
    }

    @Transactional
    public SubjectResponse update(UUID id, SubjectRequest request) {
        Subject subject = require(id);
        String code = Subject.normalizeCode(request.code());
        if (!code.equals(subject.getCode()) && subjects.existsByCode(code)) {
            throw new BusinessRuleViolationException("SUBJECT_EXISTS", "Subject code " + code + " is already used.");
        }
        subject.update(code, request.name(), request.category(), request.description());
        if (request.active() != null) {
            subject.setActive(request.active());
        }
        return mapper.toResponse(subject);
    }

    Subject require(UUID id) {
        return subjects.findById(id).orElseThrow(() -> new ResourceNotFoundException("Subject", id));
    }
}
