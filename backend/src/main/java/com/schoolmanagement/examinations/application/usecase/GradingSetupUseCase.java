package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.request.GradingRequests;
import com.schoolmanagement.examinations.application.dto.response.GradingResponses;
import com.schoolmanagement.examinations.domain.model.AssessmentType;
import com.schoolmanagement.examinations.domain.model.GradingSystem;
import com.schoolmanagement.examinations.domain.repository.AssessmentTypeRepository;
import com.schoolmanagement.examinations.domain.repository.GradingSystemRepository;
import com.schoolmanagement.examinations.domain.service.DefaultGrading;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Grading systems per education level, assessment types and their weights; Tanzanian defaults for a school. */
@Service
public class GradingSetupUseCase {

    private final GradingSystemRepository systems;
    private final AssessmentTypeRepository types;
    private final CoreApi core;

    public GradingSetupUseCase(GradingSystemRepository systems, AssessmentTypeRepository types, CoreApi core) {
        this.systems = systems;
        this.types = types;
        this.core = core;
    }

    /**
     * Creates the default assessment types and a grading system for each education level that has none. Idempotent:
     * existing rows (possibly edited by the school) are never changed.
     */
    @Transactional
    public GradingResponses.SetupResponse applyDefaults() {
        List<CoreApi.EducationLevelSummary> levels = core.educationLevels();
        int typesCreated = 0;
        for (DefaultGrading.TypeDefinition definition : DefaultGrading.ASSESSMENT_TYPES) {
            if (types.existsByCode(definition.code())) {
                continue;
            }
            AssessmentType type = new AssessmentType(definition.code(), definition.name(), definition.defaultWeight(),
                    definition.mainExamination());
            Map<UUID, BigDecimal> weights = new HashMap<>();
            for (CoreApi.EducationLevelSummary level : levels) {
                Map<String, BigDecimal> levelWeights = DefaultGrading.WEIGHTS.get(level.code());
                if (levelWeights != null && levelWeights.containsKey(definition.code())) {
                    weights.put(level.id(), levelWeights.get(definition.code()));
                }
            }
            type.replaceWeights(weights);
            types.save(type);
            typesCreated++;
        }
        int systemsCreated = 0;
        for (CoreApi.EducationLevelSummary level : levels) {
            if (systems.existsByLevelIdAndActiveTrue(level.id())) {
                continue;
            }
            DefaultGrading.SystemDefinition definition = DefaultGrading.SYSTEMS.stream()
                    .filter(d -> d.levelCode().equals(level.code())).findFirst().orElse(null);
            if (definition == null) {
                continue;
            }
            GradingSystem system = new GradingSystem(level.id(), definition.name(), definition.type());
            system.configure(definition.name(), definition.bestN(), definition.positions());
            system.replaceScales(definition.scales(), definition.divisions());
            systems.save(system);
            systemsCreated++;
        }
        return new GradingResponses.SetupResponse(systemsCreated, typesCreated);
    }

    @Transactional(readOnly = true)
    public List<GradingResponses.GradingSystemResponse> gradingSystems() {
        Map<UUID, CoreApi.EducationLevelSummary> levels = levels();
        return systems.findActive().stream()
                .sorted(Comparator.comparingInt(s -> levels.containsKey(s.getLevelId()) ? levels.get(s.getLevelId()).sequenceNumber() : 99))
                .map(s -> toResponse(s, levels)).toList();
    }

    @Transactional
    public GradingResponses.GradingSystemResponse updateGradingSystem(UUID id, GradingRequests.GradingSystemRequest request) {
        GradingSystem system = systems.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Grading system", id));
        system.configure(request.name(), request.bestNSubjects(), request.usesPositions());
        List<GradingSystem.ScaleSpec> scales = request.grades().stream().map(g -> new GradingSystem.ScaleSpec(
                g.minimumPercentage(), g.maximumPercentage(), g.grade(), g.points(), g.remarks())).toList();
        List<GradingSystem.DivisionSpec> divisions = request.divisions().stream()
                .map(d -> new GradingSystem.DivisionSpec(d.division(), d.minimumPoints(), d.maximumPoints())).toList();
        system.validateScales(scales, divisions);
        // old rows are deleted before the new ones are inserted (unique grade per system)
        system.clearScales();
        systems.flush();
        system.addScales(scales, divisions);
        systems.saveAndFlush(system);
        return toResponse(system, levels());
    }

    @Transactional(readOnly = true)
    public List<GradingResponses.AssessmentTypeResponse> assessmentTypes() {
        Map<UUID, CoreApi.EducationLevelSummary> levels = levels();
        return types.findAllWithWeights().stream().map(t -> toResponse(t, levels)).toList();
    }

    @Transactional
    public GradingResponses.AssessmentTypeResponse createAssessmentType(GradingRequests.AssessmentTypeRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (types.existsByCode(code)) {
            throw new BusinessRuleViolationException("DUPLICATE_CODE", "An assessment type with code " + code + " already exists.");
        }
        AssessmentType type = new AssessmentType(code, request.name(), request.defaultWeight(), request.mainExamination());
        type.replaceWeights(weights(request));
        types.save(type);
        return toResponse(type, levels());
    }

    @Transactional
    public GradingResponses.AssessmentTypeResponse updateAssessmentType(UUID id, GradingRequests.AssessmentTypeRequest request) {
        AssessmentType type = types.findById(id).orElseThrow(() -> new ResourceNotFoundException("Assessment type", id));
        if (!type.getCode().equalsIgnoreCase(request.code().trim())) {
            throw new BusinessRuleViolationException("CODE_FIXED", "The code of an assessment type cannot change.");
        }
        type.update(request.name(), request.defaultWeight(), request.mainExamination());
        type.replaceWeights(weights(request));
        types.saveAndFlush(type);
        return toResponse(type, levels());
    }

    private Map<UUID, BigDecimal> weights(GradingRequests.AssessmentTypeRequest request) {
        Map<UUID, CoreApi.EducationLevelSummary> levels = levels();
        Map<UUID, BigDecimal> weights = new LinkedHashMap<>();
        for (GradingRequests.LevelWeight w : request.levelWeights()) {
            if (!levels.containsKey(w.levelId())) {
                throw new ResourceNotFoundException("Education level", w.levelId());
            }
            weights.put(w.levelId(), w.weight());
        }
        return weights;
    }

    private Map<UUID, CoreApi.EducationLevelSummary> levels() {
        return core.educationLevels().stream().collect(Collectors.toMap(CoreApi.EducationLevelSummary::id, Function.identity()));
    }

    static GradingResponses.GradingSystemResponse toResponse(GradingSystem s, Map<UUID, CoreApi.EducationLevelSummary> levels) {
        CoreApi.EducationLevelSummary level = levels.get(s.getLevelId());
        var scheme = s.scheme();
        return new GradingResponses.GradingSystemResponse(s.getId(), s.getLevelId(), level == null ? null : level.code(),
                level == null ? null : level.name(), s.getName(), s.getGradingType().name(),
                s.getBestNSubjects() == null ? null : s.getBestNSubjects().intValue(), s.isUsesPositions(),
                scheme.lowerPointsBetter(),
                scheme.bands().stream().map(b -> new GradingResponses.Grade(b.min(), b.max(), b.grade(), b.points(), b.remarks())).toList(),
                scheme.divisions().stream().map(d -> new GradingResponses.Division(d.division(), d.minPoints(), d.maxPoints())).toList());
    }

    private static GradingResponses.AssessmentTypeResponse toResponse(AssessmentType t, Map<UUID, CoreApi.EducationLevelSummary> levels) {
        List<GradingResponses.LevelWeight> weights = levels.values().stream()
                .sorted(Comparator.comparingInt(CoreApi.EducationLevelSummary::sequenceNumber))
                .map(l -> new GradingResponses.LevelWeight(l.id(), l.name(),
                        t.getWeights().stream().filter(w -> w.getLevelId().equals(l.id())).map(w -> w.getWeightPercentage())
                                .findFirst().orElse(null),
                        t.weightFor(l.id())))
                .toList();
        return new GradingResponses.AssessmentTypeResponse(t.getId(), t.getCode(), t.getName(), t.getWeightPercentage(),
                t.isMainExamination(), weights);
    }
}
