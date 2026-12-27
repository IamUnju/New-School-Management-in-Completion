package com.schoolmanagement.payroll.application.usecase;

import com.schoolmanagement.payroll.application.dto.request.PayrollRequests;
import com.schoolmanagement.payroll.application.dto.response.PayrollResponses;
import com.schoolmanagement.payroll.domain.model.ComponentRate;
import com.schoolmanagement.payroll.domain.model.SalaryAssignment;
import com.schoolmanagement.payroll.domain.model.SalaryComponent;
import com.schoolmanagement.payroll.domain.model.SalaryStructure;
import com.schoolmanagement.payroll.domain.repository.SalaryAssignmentRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryComponentRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryStructureRepository;
import com.schoolmanagement.payroll.domain.service.DefaultPayroll;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Salary components with effective-dated rates, salary structures, and the Tanzanian defaults of a school. */
@Service
public class PayrollSetupUseCase {

    public static final String STANDARD_STRUCTURE = "Standard";

    private final SalaryComponentRepository components;
    private final SalaryStructureRepository structures;
    private final SalaryAssignmentRepository assignments;
    private final Clock clock;

    public PayrollSetupUseCase(SalaryComponentRepository components, SalaryStructureRepository structures,
                               SalaryAssignmentRepository assignments, Clock clock) {
        this.components = components;
        this.structures = structures;
        this.assignments = assignments;
        this.clock = clock;
    }

    /** Creates the default components (with rates) and the Standard structure where missing. Idempotent. */
    @Transactional
    public List<PayrollResponses.Component> applyDefaults() {
        Map<String, SalaryComponent> byCode = new LinkedHashMap<>();
        for (DefaultPayroll.ComponentDefinition d : DefaultPayroll.COMPONENTS) {
            SalaryComponent component = components.findByCode(d.code()).orElse(null);
            if (component == null) {
                component = new SalaryComponent(d.code(), d.name(), d.type(), d.calculation(), d.taxable(), d.statutory(), d.sortOrder());
                component.replaceRates(d.rates().stream().map(r -> new SalaryComponent.RateSpec(DefaultPayroll.EFFECTIVE_FROM, null,
                        r.lower(), r.upper(), r.fixedAmount(), r.ratePercent())).toList());
                component = components.save(component);
            }
            byCode.put(d.code(), component);
        }
        if (!structures.existsByNameIgnoreCase(STANDARD_STRUCTURE)) {
            SalaryStructure standard = new SalaryStructure(STANDARD_STRUCTURE, "Basic, allowances and statutory deductions");
            Map<SalaryComponent, BigDecimal> items = new LinkedHashMap<>();
            DefaultPayroll.COMPONENTS.stream().filter(d -> d.inStandardStructure() && !d.code().equals(DefaultPayroll.BASIC))
                    .forEach(d -> items.put(byCode.get(d.code()), null));
            standard.replaceComponents(items);
            structures.save(standard);
        }
        components.flush();
        return components();
    }

    // ---- components

    @Transactional(readOnly = true)
    public List<PayrollResponses.Component> components() {
        return components.findAllWithRates().stream().map(PayrollSetupUseCase::toResponse).toList();
    }

    @Transactional
    public PayrollResponses.Component createComponent(PayrollRequests.ComponentRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (components.existsByCode(code)) {
            throw new BusinessRuleViolationException("DUPLICATE_CODE", "A component with code " + code + " already exists.");
        }
        SalaryComponent component = new SalaryComponent(code, request.name(), request.type(), request.calculation(),
                request.taxable(), request.statutory(), request.sortOrder());
        component.update(request.name(), request.calculation(), request.taxable(), request.statutory(), request.sortOrder(),
                request.active());
        component.replaceRates(specs(request));
        return toResponse(components.save(component));
    }

    @Transactional
    public PayrollResponses.Component updateComponent(UUID id, PayrollRequests.ComponentRequest request) {
        SalaryComponent component = components.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Component", id));
        if (!component.getCode().equalsIgnoreCase(request.code().trim()) || component.getType() != request.type()) {
            throw new BusinessRuleViolationException("COMPONENT_FIXED", "The code and type of a component cannot change.");
        }
        component.update(request.name(), request.calculation(), request.taxable(), request.statutory(), request.sortOrder(),
                request.active());
        component.replaceRates(specs(request));
        components.saveAndFlush(component);
        return toResponse(component);
    }

    private static List<SalaryComponent.RateSpec> specs(PayrollRequests.ComponentRequest request) {
        return request.rates().stream().map(r -> new SalaryComponent.RateSpec(r.effectiveFrom(), r.effectiveTo(), r.lowerBound(),
                r.upperBound(), r.fixedAmount(), r.ratePercent())).toList();
    }

    static PayrollResponses.Component toResponse(SalaryComponent c) {
        return new PayrollResponses.Component(c.getId(), c.getCode(), c.getName(), c.getType().name(), c.getCalculation().name(),
                c.isTaxable(), c.isStatutory(), c.isActive(), c.getSortOrder(),
                c.getRates().stream()
                        .sorted(Comparator.comparing(ComponentRate::getEffectiveFrom).reversed()
                                .thenComparing(r -> r.getLowerBound() == null ? BigDecimal.ZERO : r.getLowerBound()))
                        .map(r -> new PayrollResponses.Rate(r.getEffectiveFrom(), r.getEffectiveTo(), r.getLowerBound(),
                                r.getUpperBound(), r.getFixedAmount(), r.getRatePercent()))
                        .toList());
    }

    // ---- structures

    @Transactional(readOnly = true)
    public List<PayrollResponses.Structure> structures() {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, Long> counts = assignments.findAllWithStructure().stream()
                .filter(a -> a.overlaps(today, today))
                .collect(Collectors.groupingBy(a -> a.getStructure().getId(), Collectors.counting()));
        return structures.findAllDetailed().stream().map(s -> toResponse(s, counts.getOrDefault(s.getId(), 0L))).toList();
    }

    @Transactional
    public PayrollResponses.Structure createStructure(PayrollRequests.StructureRequest request) {
        if (structures.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessRuleViolationException("DUPLICATE_NAME", "A structure with this name already exists.");
        }
        SalaryStructure structure = new SalaryStructure(request.name(), request.description());
        structure.update(request.name(), request.description(), request.active());
        structure.replaceComponents(items(request));
        return toResponse(structures.save(structure), 0);
    }

    @Transactional
    public PayrollResponses.Structure updateStructure(UUID id, PayrollRequests.StructureRequest request) {
        SalaryStructure structure = structures.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Structure", id));
        structure.update(request.name(), request.description(), request.active());
        structure.replaceComponents(items(request));
        structures.saveAndFlush(structure);
        return structures().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
    }

    private Map<SalaryComponent, BigDecimal> items(PayrollRequests.StructureRequest request) {
        Map<SalaryComponent, BigDecimal> items = new LinkedHashMap<>();
        for (PayrollRequests.StructureItem item : request.components()) {
            SalaryComponent component = components.findById(item.componentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Component", item.componentId()));
            if (items.containsKey(component)) {
                throw new BusinessRuleViolationException("DUPLICATE_COMPONENT", "A component appears twice.");
            }
            items.put(component, item.defaultAmount());
        }
        return items;
    }

    private static PayrollResponses.Structure toResponse(SalaryStructure s, long employees) {
        return new PayrollResponses.Structure(s.getId(), s.getName(), s.getDescription(), s.isActive(),
                s.getComponents().stream()
                        .sorted(Comparator.comparingInt(c -> c.getComponent().getSortOrder()))
                        .map(c -> new PayrollResponses.StructureItem(c.getComponent().getId(), c.getComponent().getCode(),
                                c.getComponent().getName(), c.getComponent().getType().name(), c.getDefaultAmount()))
                        .toList(),
                employees);
    }

    /** Used by the salary screens: the assignment that applies on a date. */
    static java.util.Optional<SalaryAssignment> currentOf(List<SalaryAssignment> ofEmployee, LocalDate date) {
        return ofEmployee.stream().filter(a -> a.overlaps(date, date)).max(Comparator.comparing(SalaryAssignment::getEffectiveFrom));
    }
}
