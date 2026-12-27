package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.application.dto.request.CopyFeeStructuresRequest;
import com.schoolmanagement.finance.application.dto.request.FeeCategoryRequest;
import com.schoolmanagement.finance.application.dto.request.FeeStructureRequest;
import com.schoolmanagement.finance.application.dto.request.ScholarshipRequest;
import com.schoolmanagement.finance.application.dto.response.FeeCategoryResponse;
import com.schoolmanagement.finance.application.dto.response.FeeStructureResponse;
import com.schoolmanagement.finance.application.dto.response.ScholarshipResponse;
import com.schoolmanagement.finance.domain.model.FeeCategory;
import com.schoolmanagement.finance.domain.model.FeeStructure;
import com.schoolmanagement.finance.domain.model.FeeStructureItem;
import com.schoolmanagement.finance.domain.model.FeeStructureStatus;
import com.schoolmanagement.finance.domain.model.Scholarship;
import com.schoolmanagement.finance.domain.repository.FeeCategoryRepository;
import com.schoolmanagement.finance.domain.repository.FeeStructureRepository;
import com.schoolmanagement.finance.domain.repository.ScholarshipRepository;
import com.schoolmanagement.finance.domain.repository.StudentScholarshipRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Fee categories, fee structures per grade level and year (with copy from last year) and scholarships. */
@Service
public class ManageFeeSetupUseCase {

    private final FeeCategoryRepository categories;
    private final FeeStructureRepository structures;
    private final ScholarshipRepository scholarships;
    private final StudentScholarshipRepository awards;
    private final CoreApi core;

    public ManageFeeSetupUseCase(FeeCategoryRepository categories, FeeStructureRepository structures,
                                 ScholarshipRepository scholarships, StudentScholarshipRepository awards, CoreApi core) {
        this.categories = categories;
        this.structures = structures;
        this.scholarships = scholarships;
        this.awards = awards;
        this.core = core;
    }

    // ---------------------------------------------------------------- categories

    @Transactional(readOnly = true)
    public List<FeeCategoryResponse> categories() {
        return categories.findAllByOrderByNameAsc().stream().map(FeeCategoryResponse::from).toList();
    }

    @Transactional
    public FeeCategoryResponse createCategory(FeeCategoryRequest request) {
        FeeCategory category = new FeeCategory(request.name(), request.code(), request.appliesTo());
        if (categories.existsByCode(category.getCode())) {
            throw new BusinessRuleViolationException("DUPLICATE_CODE", "A fee category with code " + category.getCode() + " exists.");
        }
        return FeeCategoryResponse.from(categories.save(category));
    }

    @Transactional
    public FeeCategoryResponse updateCategory(UUID id, FeeCategoryRequest request) {
        FeeCategory category = categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fee category", id));
        String code = request.code() == null ? "" : request.code().trim().toUpperCase(java.util.Locale.ROOT);
        categories.findByCode(code).filter(other -> !other.equals(category)).ifPresent(other -> {
            throw new BusinessRuleViolationException("DUPLICATE_CODE", "A fee category with code " + code + " exists.");
        });
        category.update(request.name(), request.code(), request.appliesTo());
        return FeeCategoryResponse.from(category);
    }

    /** Fails with 409 (database integrity) when the category is used by a structure or invoice. */
    @Transactional
    public void deleteCategory(UUID id) {
        FeeCategory category = categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fee category", id));
        categories.delete(category);
        categories.flush();
    }

    // ---------------------------------------------------------------- structures

    @Transactional(readOnly = true)
    public List<FeeStructureResponse> structures(UUID academicYearId) {
        Map<UUID, String> grades = gradeNames();
        Map<UUID, String> terms = termNames(academicYearId);
        Map<UUID, Integer> order = gradeOrder();
        return structures.findByYear(academicYearId).stream()
                .sorted(Comparator.comparing((FeeStructure s) -> order.getOrDefault(s.getGradeLevelId(), 999))
                        .thenComparing(s -> s.getStatus().ordinal()).thenComparing(FeeStructure::getName))
                .map(s -> FeeStructureResponse.from(s, grades.get(s.getGradeLevelId()), terms)).toList();
    }

    @Transactional(readOnly = true)
    public FeeStructureResponse structure(UUID id) {
        return toResponse(requireStructure(id));
    }

    @Transactional
    public FeeStructureResponse createStructure(FeeStructureRequest request) {
        validateYearAndGrade(request.academicYearId(), request.gradeLevelId());
        FeeStructure structure = new FeeStructure(request.academicYearId(), request.gradeLevelId(), request.name(),
                request.effectiveFrom(), request.effectiveTo());
        structure.replaceItems(itemSpecs(request.academicYearId(), request.items()));
        return toResponse(structures.save(structure));
    }

    @Transactional
    public FeeStructureResponse updateStructure(UUID id, FeeStructureRequest request) {
        FeeStructure structure = requireStructure(id);
        if (!structure.getAcademicYearId().equals(request.academicYearId())
                || !structure.getGradeLevelId().equals(request.gradeLevelId())) {
            throw new BusinessRuleViolationException("YEAR_GRADE_FIXED",
                    "The year and grade level of a fee structure cannot change. Create a new structure instead.");
        }
        if (structure.getStatus() != FeeStructureStatus.DRAFT) {
            throw new BusinessRuleViolationException("NOT_DRAFT",
                    "Only a draft fee structure can be changed. Copy it to a new draft instead.");
        }
        structure.update(request.name(), request.effectiveFrom(), request.effectiveTo());
        structure.replaceItems(itemSpecs(structure.getAcademicYearId(), request.items()));
        return toResponse(structure);
    }

    /** Activates a draft; the structure that was active for the same year and grade level is archived. */
    @Transactional
    public FeeStructureResponse activate(UUID id) {
        FeeStructure structure = requireStructure(id);
        for (FeeStructure active : structures.findByYearGradeAndStatus(structure.getAcademicYearId(),
                structure.getGradeLevelId(), FeeStructureStatus.ACTIVE)) {
            if (!active.equals(structure)) {
                active.archive();
            }
        }
        structures.flush();
        structure.activate();
        return toResponse(structure);
    }

    @Transactional
    public FeeStructureResponse archive(UUID id) {
        FeeStructure structure = requireStructure(id);
        structure.archive();
        return toResponse(structure);
    }

    @Transactional
    public void deleteStructure(UUID id) {
        FeeStructure structure = requireStructure(id);
        if (structure.getStatus() != FeeStructureStatus.DRAFT) {
            throw new BusinessRuleViolationException("NOT_DRAFT", "Only a draft fee structure can be deleted; archive it instead.");
        }
        structures.delete(structure);
    }

    /** Draft copy of a structure in the same year (e.g. to change fees in the middle of the year). */
    @Transactional
    public FeeStructureResponse duplicate(UUID id) {
        FeeStructure source = requireStructure(id);
        FeeStructure copy = new FeeStructure(source.getAcademicYearId(), source.getGradeLevelId(),
                truncate(source.getName() + " (copy)"), source.getEffectiveFrom(), source.getEffectiveTo());
        copy.replaceItems(source.getItems().stream().map(i -> new FeeStructure.ItemSpec(i.getCategory(), i.getTermId(),
                i.getAmount(), i.getDueDate())).toList());
        return toResponse(structures.save(copy));
    }

    /**
     * Copies a year's structures into DRAFT structures of another year: for each grade level, the ACTIVE structure
     * (or else the most recent one). Terms are matched by term number and due dates move by the difference between
     * the two years' start dates. Grade levels that already have a structure in the target year are skipped.
     */
    @Transactional
    public List<FeeStructureResponse> copyFromYear(CopyFeeStructuresRequest request) {
        if (request.fromAcademicYearId().equals(request.toAcademicYearId())) {
            throw new BusinessRuleViolationException("SAME_YEAR", "Choose two different academic years.");
        }
        CoreApi.AcademicYearSummary from = core.findAcademicYear(request.fromAcademicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", request.fromAcademicYearId()));
        CoreApi.AcademicYearSummary to = core.findAcademicYear(request.toAcademicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", request.toAcademicYearId()));
        Map<Integer, UUID> targetTerms = core.termsOfYear(to.id()).stream()
                .collect(Collectors.toMap(CoreApi.TermSummary::termNumber, CoreApi.TermSummary::id));
        Map<UUID, Integer> sourceTermNumbers = core.termsOfYear(from.id()).stream()
                .collect(Collectors.toMap(CoreApi.TermSummary::id, CoreApi.TermSummary::termNumber));
        long shiftDays = java.time.temporal.ChronoUnit.DAYS.between(from.startDate(), to.startDate());

        Map<UUID, List<FeeStructure>> byGrade = structures.findByYear(from.id()).stream()
                .collect(Collectors.groupingBy(FeeStructure::getGradeLevelId));
        java.util.Set<UUID> gradesInTarget = structures.findByYear(to.id()).stream()
                .map(FeeStructure::getGradeLevelId).collect(Collectors.toSet());
        if (byGrade.isEmpty()) {
            throw new BusinessRuleViolationException("NOTHING_TO_COPY", "The year " + from.name() + " has no fee structures.");
        }
        List<FeeStructure> created = new ArrayList<>();
        for (Map.Entry<UUID, List<FeeStructure>> entry : byGrade.entrySet()) {
            if (gradesInTarget.contains(entry.getKey())) {
                continue;
            }
            FeeStructure source = entry.getValue().stream().filter(FeeStructure::isActive).findFirst()
                    .orElseGet(() -> entry.getValue().stream().max(Comparator.comparing(FeeStructure::getEffectiveFrom)).orElseThrow());
            String name = source.getName().contains(from.name()) ? source.getName().replace(from.name(), to.name())
                    : source.getName() + " " + to.name();
            FeeStructure copy = new FeeStructure(to.id(), source.getGradeLevelId(), truncate(name), to.startDate(), null);
            List<FeeStructure.ItemSpec> items = new ArrayList<>();
            for (FeeStructureItem item : source.getItems()) {
                UUID targetTerm = null;
                if (item.getTermId() != null) {
                    Integer number = sourceTermNumbers.get(item.getTermId());
                    targetTerm = number == null ? null : targetTerms.get(number);
                    if (targetTerm == null) {
                        continue; // the new year has fewer terms
                    }
                }
                LocalDate due = item.getDueDate() == null ? null : item.getDueDate().plusDays(shiftDays);
                items.add(new FeeStructure.ItemSpec(item.getCategory(), targetTerm, item.getAmount(), due));
            }
            copy.replaceItems(items);
            created.add(structures.save(copy));
        }
        if (created.isEmpty()) {
            throw new BusinessRuleViolationException("ALREADY_COPIED",
                    "Every grade level already has a fee structure in " + to.name() + ".");
        }
        Map<UUID, String> grades = gradeNames();
        Map<UUID, String> terms = termNames(to.id());
        return created.stream().map(s -> FeeStructureResponse.from(s, grades.get(s.getGradeLevelId()), terms)).toList();
    }

    // ---------------------------------------------------------------- scholarships

    @Transactional(readOnly = true)
    public List<ScholarshipResponse> scholarships() {
        return scholarships.findAllByOrderByNameAsc().stream()
                .map(s -> ScholarshipResponse.from(s, awards.countByScholarshipId(s.getId()))).toList();
    }

    @Transactional
    public ScholarshipResponse createScholarship(ScholarshipRequest request) {
        Scholarship s = scholarships.save(new Scholarship(request.name(), request.type(), request.value(), request.sponsorName()));
        return ScholarshipResponse.from(s, 0);
    }

    @Transactional
    public ScholarshipResponse updateScholarship(UUID id, ScholarshipRequest request) {
        Scholarship s = scholarships.findById(id).orElseThrow(() -> new ResourceNotFoundException("Scholarship", id));
        s.update(request.name(), request.type(), request.value(), request.sponsorName());
        return ScholarshipResponse.from(s, awards.countByScholarshipId(id));
    }

    @Transactional
    public void deleteScholarship(UUID id) {
        Scholarship s = scholarships.findById(id).orElseThrow(() -> new ResourceNotFoundException("Scholarship", id));
        if (awards.countByScholarshipId(id) > 0) {
            throw new BusinessRuleViolationException("SCHOLARSHIP_IN_USE", "Students hold this scholarship; end their awards first.");
        }
        scholarships.delete(s);
    }

    // ---------------------------------------------------------------- helpers

    private List<FeeStructure.ItemSpec> itemSpecs(UUID academicYearId, List<FeeStructureRequest.Item> items) {
        Map<UUID, FeeCategory> byId = categories.findAllById(items.stream().map(FeeStructureRequest.Item::categoryId)
                .filter(Objects::nonNull).distinct().toList()).stream().collect(Collectors.toMap(FeeCategory::getId, Function.identity()));
        java.util.Set<UUID> yearTerms = core.termsOfYear(academicYearId).stream().map(CoreApi.TermSummary::id)
                .collect(Collectors.toSet());
        return items.stream().map(item -> {
            FeeCategory category = Optional.ofNullable(byId.get(item.categoryId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Fee category", item.categoryId()));
            if (item.termId() != null && !yearTerms.contains(item.termId())) {
                throw new BusinessRuleViolationException("TERM_NOT_IN_YEAR", "A fee refers to a term of another year.");
            }
            return new FeeStructure.ItemSpec(category, item.termId(), item.amount(), item.dueDate());
        }).toList();
    }

    private void validateYearAndGrade(UUID yearId, UUID gradeId) {
        core.findAcademicYear(yearId).orElseThrow(() -> new ResourceNotFoundException("Academic year", yearId));
        core.findGradeLevel(gradeId).orElseThrow(() -> new ResourceNotFoundException("Grade level", gradeId));
    }

    private FeeStructure requireStructure(UUID id) {
        return structures.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Fee structure", id));
    }

    private FeeStructureResponse toResponse(FeeStructure s) {
        return FeeStructureResponse.from(s, core.findGradeLevel(s.getGradeLevelId()).map(CoreApi.GradeLevelSummary::name).orElse(null),
                termNames(s.getAcademicYearId()));
    }

    private Map<UUID, String> termNames(UUID yearId) {
        Map<UUID, String> names = new HashMap<>();
        core.termsOfYear(yearId).forEach(t -> names.put(t.id(), t.name()));
        return names;
    }

    private Map<UUID, String> gradeNames() {
        Map<UUID, String> names = new HashMap<>();
        core.gradeLevelsInOrder().forEach(g -> names.put(g.id(), g.name()));
        return names;
    }

    private Map<UUID, Integer> gradeOrder() {
        Map<UUID, Integer> order = new HashMap<>();
        core.gradeLevelsInOrder().forEach(g -> order.put(g.id(), g.sequenceNumber()));
        return order;
    }

    private static String truncate(String value) {
        return value.length() > 150 ? value.substring(0, 150) : value;
    }
}
