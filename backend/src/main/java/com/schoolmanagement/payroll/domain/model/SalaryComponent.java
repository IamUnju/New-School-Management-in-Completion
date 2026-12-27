package com.schoolmanagement.payroll.domain.model;

import com.schoolmanagement.payroll.domain.service.PayrollCalculator;
import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * A pay component (basic, allowance, PAYE, NSSF, HESLB, loan, employer contribution) with effective-dated rates.
 * Statutory changes are new rates, never code changes.
 */
@Entity
@Table(schema = "payroll", name = "salary_components")
@AttributeOverride(name = "id", column = @Column(name = "component_id"))
@AuditedEntity
@Getter
public class SalaryComponent extends TenantOwnedEntity {

    @Column(name = "component_code", nullable = false, updatable = false)
    private String code;

    @Column(name = "component_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "component_type", nullable = false)
    private ComponentType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_type", nullable = false)
    private CalculationType calculation;

    @Column(name = "is_taxable", nullable = false)
    private boolean taxable;

    @Column(name = "is_statutory", nullable = false)
    private boolean statutory;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "sort_order", nullable = false)
    private short sortOrder;

    @OneToMany(mappedBy = "component", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ComponentRate> rates = new LinkedHashSet<>();

    protected SalaryComponent() {
    }

    public SalaryComponent(String code, String name, ComponentType type, CalculationType calculation, boolean taxable,
                           boolean statutory, int sortOrder) {
        if (code == null || !code.trim().matches("[A-Za-z0-9_]{2,30}")) {
            throw new BusinessRuleViolationException("INVALID_CODE", "The code must be 2–30 letters, digits or _.");
        }
        this.code = code.trim().toUpperCase(Locale.ROOT);
        this.type = Objects.requireNonNull(type);
        this.active = true;
        update(name, calculation, taxable, statutory, sortOrder, true);
    }

    public void update(String newName, CalculationType newCalculation, boolean isTaxable, boolean isStatutory, int order,
                       boolean isActive) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The component name is required (max 100 characters).");
        }
        if (newCalculation == null) {
            throw new BusinessRuleViolationException("CALCULATION_REQUIRED", "Choose how the amount is calculated.");
        }
        if (type == ComponentType.EARNING && (newCalculation == CalculationType.PERCENT_OF_GROSS || newCalculation == CalculationType.TAX_TABLE)) {
            throw new BusinessRuleViolationException("INVALID_EARNING", "An earning can only be a fixed amount or a percentage of basic pay.");
        }
        if (isBasic() && newCalculation != CalculationType.FIXED) {
            throw new BusinessRuleViolationException("BASIC_FIXED", "Basic salary is a fixed amount per employee.");
        }
        this.name = newName.trim();
        this.calculation = newCalculation;
        this.taxable = isTaxable;
        this.statutory = isStatutory;
        this.sortOrder = (short) order;
        this.active = isActive || isBasic();
    }

    public boolean isBasic() {
        return "BASIC".equals(code);
    }

    public record RateSpec(LocalDate effectiveFrom, LocalDate effectiveTo, BigDecimal lowerBound, BigDecimal upperBound,
                           BigDecimal fixedAmount, BigDecimal ratePercent) {
    }

    /** Replaces all rates after checking them (no overlapping periods; tax brackets contiguous within a period). */
    public void replaceRates(List<RateSpec> specs) {
        for (RateSpec s : specs) {
            if (s.effectiveFrom() == null) {
                throw new BusinessRuleViolationException("DATE_REQUIRED", "Every rate needs the date it applies from.");
            }
            if (s.effectiveTo() != null && s.effectiveTo().isBefore(s.effectiveFrom())) {
                throw new BusinessRuleViolationException("INVALID_DATES", "A rate cannot end before it starts.");
            }
            if ((s.fixedAmount() != null && s.fixedAmount().signum() < 0) || (s.ratePercent() != null
                    && (s.ratePercent().signum() < 0 || s.ratePercent().compareTo(new BigDecimal("100")) > 0))) {
                throw new BusinessRuleViolationException("INVALID_RATE", "Amounts cannot be negative and percentages must be 0–100.");
            }
        }
        if (calculation == CalculationType.TAX_TABLE) {
            checkBrackets(specs);
        } else {
            List<RateSpec> sorted = new ArrayList<>(specs);
            sorted.sort(Comparator.comparing(RateSpec::effectiveFrom));
            for (int i = 1; i < sorted.size(); i++) {
                RateSpec previous = sorted.get(i - 1);
                if (previous.effectiveTo() == null || !previous.effectiveTo().isBefore(sorted.get(i).effectiveFrom())) {
                    throw new BusinessRuleViolationException("OVERLAPPING_RATES",
                            "Rates overlap: end the earlier rate before the next one starts.");
                }
            }
        }
        rates.clear();
        specs.forEach(s -> rates.add(new ComponentRate(this, s)));
    }

    private static void checkBrackets(List<RateSpec> specs) {
        // brackets with the same start date form one table
        var tables = specs.stream().collect(java.util.stream.Collectors.groupingBy(RateSpec::effectiveFrom));
        for (List<RateSpec> table : tables.values()) {
            List<RateSpec> sorted = new ArrayList<>(table);
            sorted.sort(Comparator.comparing(s -> s.lowerBound() == null ? BigDecimal.ZERO : s.lowerBound()));
            for (int i = 0; i < sorted.size(); i++) {
                RateSpec s = sorted.get(i);
                BigDecimal lower = s.lowerBound() == null ? BigDecimal.ZERO : s.lowerBound();
                if (s.upperBound() != null && s.upperBound().compareTo(lower) <= 0) {
                    throw new BusinessRuleViolationException("INVALID_BRACKET", "A bracket's upper bound must be above its lower bound.");
                }
                if (i > 0) {
                    RateSpec previous = sorted.get(i - 1);
                    if (previous.upperBound() == null || previous.upperBound().compareTo(lower) != 0) {
                        throw new BusinessRuleViolationException("BRACKETS_NOT_CONTIGUOUS",
                                "Each tax bracket must start where the previous one ends.");
                    }
                }
            }
        }
        var starts = new ArrayList<>(tables.keySet());
        starts.sort(Comparator.naturalOrder());
        for (int i = 1; i < starts.size(); i++) {
            LocalDate previousEnd = tables.get(starts.get(i - 1)).getFirst().effectiveTo();
            if (previousEnd == null || !previousEnd.isBefore(starts.get(i))) {
                throw new BusinessRuleViolationException("OVERLAPPING_RATES",
                        "Tax tables overlap: end the earlier table before the next one starts.");
            }
        }
    }

    /** The rates (for a tax table: the brackets) valid on a date. */
    public List<PayrollCalculator.Rate> ratesOn(LocalDate date) {
        return rates.stream().filter(r -> r.validOn(date))
                .sorted(Comparator.comparing(r -> r.getLowerBound() == null ? BigDecimal.ZERO : r.getLowerBound()))
                .map(r -> new PayrollCalculator.Rate(r.getLowerBound(), r.getUpperBound(), r.getFixedAmount(), r.getRatePercent()))
                .toList();
    }
}
