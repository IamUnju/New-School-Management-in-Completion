package com.schoolmanagement.payroll.domain.service;

import com.schoolmanagement.payroll.domain.model.CalculationType;
import com.schoolmanagement.payroll.domain.model.ComponentType;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Pure pay rules for one employee and one period. Every rate comes from data (effective-dated component rates), never
 * from code.
 * <ol>
 *   <li>Basic pay is reduced for approved unpaid leave: basic × (working days − unpaid days) ÷ working days.</li>
 *   <li>Earnings: FIXED (employee amount, else structure default, else the rate's fixed amount) or PERCENT_OF_BASIC.
 *       Gross = earned basic + earnings; taxable pay = earned basic + taxable earnings.</li>
 *   <li>Deductions marked not taxable (pre-tax, e.g. the employee's NSSF share) are taken first; taxable income =
 *       taxable pay − pre-tax deductions.</li>
 *   <li>TAX_TABLE deductions (PAYE): the bracket whose lower bound is the highest not above the income;
 *       tax = bracket fixed amount + rate % × (income − lower bound).</li>
 *   <li>The remaining (after-tax) deductions: HESLB, loans …</li>
 *   <li>Employer contributions are computed on the same bases but are not taken from pay.</li>
 *   <li>Net = gross − all deductions. Amounts are rounded to 2 decimals, half up.</li>
 * </ol>
 */
public final class PayrollCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private PayrollCalculator() {
    }

    /** One bracket or rate valid on the pay date. {@code upper} null = no upper bound. */
    public record Rate(BigDecimal lower, BigDecimal upper, BigDecimal fixedAmount, BigDecimal ratePercent) {
        public Rate {
            fixedAmount = fixedAmount == null ? BigDecimal.ZERO : fixedAmount;
            ratePercent = ratePercent == null ? BigDecimal.ZERO : ratePercent;
        }
    }

    /**
     * A component that applies to the employee.
     *
     * @param amount employee or structure amount for FIXED components (null = use the rate's fixed amount)
     */
    public record Line(UUID componentId, String code, String name, ComponentType type, CalculationType calculation,
                       boolean taxable, int sortOrder, BigDecimal amount, List<Rate> rates) {
        public Line {
            rates = rates == null ? List.of() : List.copyOf(rates);
        }
    }

    /** The basic-pay component (code BASIC) of the school. */
    public record Basic(UUID componentId, String code, String name) {
    }

    public record Input(Basic basicComponent, BigDecimal basicSalary, int workingDays, BigDecimal unpaidLeaveDays,
                        List<Line> components) {
    }

    public record Item(UUID componentId, String code, String name, ComponentType type, BigDecimal amount, int sortOrder) {
    }

    public record Result(BigDecimal basicSalary, BigDecimal earnedBasic, BigDecimal unpaidLeaveDeduction, BigDecimal gross,
                         BigDecimal taxableIncome, BigDecimal totalDeductions, BigDecimal net,
                         BigDecimal employerContributions, List<Item> items, List<String> warnings) {

        public Optional<Item> item(String code) {
            return items.stream().filter(i -> i.code().equals(code)).findFirst();
        }
    }

    public static Result calculate(Input input) {
        if (input.basicSalary() == null || input.basicSalary().signum() < 0) {
            throw new BusinessRuleViolationException("INVALID_SALARY", "The basic salary cannot be negative.");
        }
        if (input.workingDays() <= 0) {
            throw new BusinessRuleViolationException("INVALID_WORKING_DAYS", "The period needs at least one working day.");
        }
        List<String> warnings = new ArrayList<>();
        BigDecimal unpaid = input.unpaidLeaveDays() == null ? BigDecimal.ZERO : input.unpaidLeaveDays();
        BigDecimal days = BigDecimal.valueOf(input.workingDays());
        if (unpaid.compareTo(days) > 0) {
            unpaid = days;
        }
        BigDecimal basic = money(input.basicSalary());
        BigDecimal earnedBasic = money(basic.multiply(days.subtract(unpaid)).divide(days, 6, RoundingMode.HALF_UP));
        BigDecimal unpaidDeduction = basic.subtract(earnedBasic);

        List<Item> items = new ArrayList<>();
        items.add(new Item(input.basicComponent().componentId(), input.basicComponent().code(), input.basicComponent().name(),
                ComponentType.EARNING, earnedBasic, 0));

        List<Line> lines = input.components().stream()
                .sorted(Comparator.comparingInt(Line::sortOrder).thenComparing(Line::code)).toList();

        // earnings
        BigDecimal gross = earnedBasic;
        BigDecimal taxablePay = earnedBasic;
        for (Line line : lines) {
            if (line.type() != ComponentType.EARNING) {
                continue;
            }
            if (line.calculation() == CalculationType.PERCENT_OF_GROSS || line.calculation() == CalculationType.TAX_TABLE) {
                throw new BusinessRuleViolationException("INVALID_EARNING",
                        line.name() + ": an earning can only be a fixed amount or a percentage of basic pay.");
            }
            BigDecimal amount = simple(line, earnedBasic, BigDecimal.ZERO);
            items.add(item(line, amount));
            gross = gross.add(amount);
            if (line.taxable()) {
                taxablePay = taxablePay.add(amount);
            }
        }

        // pre-tax deductions
        BigDecimal deductions = BigDecimal.ZERO;
        BigDecimal preTax = BigDecimal.ZERO;
        for (Line line : lines) {
            if (line.type() == ComponentType.DEDUCTION && !line.taxable() && line.calculation() != CalculationType.TAX_TABLE) {
                BigDecimal amount = simple(line, earnedBasic, gross);
                items.add(item(line, amount));
                preTax = preTax.add(amount);
            }
        }
        deductions = deductions.add(preTax);
        BigDecimal taxableIncome = taxablePay.subtract(preTax).max(BigDecimal.ZERO);

        // tax
        for (Line line : lines) {
            if (line.type() == ComponentType.DEDUCTION && line.calculation() == CalculationType.TAX_TABLE) {
                if (line.rates().isEmpty()) {
                    warnings.add(line.name() + " has no tax table for this period.");
                }
                BigDecimal tax = tax(line.rates(), taxableIncome);
                items.add(item(line, tax));
                deductions = deductions.add(tax);
            }
        }

        // after-tax deductions
        for (Line line : lines) {
            if (line.type() == ComponentType.DEDUCTION && line.taxable() && line.calculation() != CalculationType.TAX_TABLE) {
                BigDecimal amount = simple(line, earnedBasic, gross);
                items.add(item(line, amount));
                deductions = deductions.add(amount);
            }
        }

        // employer contributions
        BigDecimal employer = BigDecimal.ZERO;
        for (Line line : lines) {
            if (line.type() == ComponentType.EMPLOYER_CONTRIBUTION) {
                BigDecimal amount = line.calculation() == CalculationType.TAX_TABLE ? tax(line.rates(), gross)
                        : simple(line, earnedBasic, gross);
                items.add(item(line, amount));
                employer = employer.add(amount);
            }
        }

        BigDecimal net = gross.subtract(deductions);
        if (net.signum() < 0) {
            warnings.add("Deductions are larger than gross pay.");
        }
        return new Result(basic, earnedBasic, unpaidDeduction, money(gross), money(taxableIncome), money(deductions),
                money(net), money(employer), List.copyOf(items), List.copyOf(warnings));
    }

    /** Tax from a bracket table: the bracket with the highest lower bound not above the income. */
    public static BigDecimal tax(List<Rate> brackets, BigDecimal income) {
        if (income == null || income.signum() <= 0) {
            return money(BigDecimal.ZERO);
        }
        Optional<Rate> bracket = brackets.stream()
                .filter(r -> lower(r).compareTo(income) <= 0 && (r.upper() == null || income.compareTo(r.upper()) <= 0))
                .max(Comparator.comparing(PayrollCalculator::lower));
        if (bracket.isEmpty()) {
            // above every closed bracket: use the bracket with the highest lower bound
            bracket = brackets.stream().max(Comparator.comparing(PayrollCalculator::lower));
        }
        return bracket.map(r -> money(r.fixedAmount().add(percent(income.subtract(lower(r)), r.ratePercent()))))
                .orElse(money(BigDecimal.ZERO));
    }

    private static BigDecimal simple(Line line, BigDecimal basic, BigDecimal gross) {
        Rate rate = line.rates().isEmpty() ? null : line.rates().getFirst();
        return switch (line.calculation()) {
            case FIXED -> money(line.amount() != null ? line.amount() : rate == null ? BigDecimal.ZERO : rate.fixedAmount());
            case PERCENT_OF_BASIC -> line.amount() != null ? money(line.amount())
                    : money(rate == null ? BigDecimal.ZERO : percent(basic, rate.ratePercent()));
            case PERCENT_OF_GROSS -> line.amount() != null ? money(line.amount())
                    : money(rate == null ? BigDecimal.ZERO : percent(gross, rate.ratePercent()));
            case TAX_TABLE -> tax(line.rates(), gross);
        };
    }

    private static Item item(Line line, BigDecimal amount) {
        return new Item(line.componentId(), line.code(), line.name(), line.type(), money(amount), line.sortOrder());
    }

    private static BigDecimal lower(Rate r) {
        return r.lower() == null ? BigDecimal.ZERO : r.lower();
    }

    private static BigDecimal percent(BigDecimal base, BigDecimal ratePercent) {
        return base.multiply(ratePercent).divide(HUNDRED, 6, RoundingMode.HALF_UP);
    }

    static BigDecimal money(BigDecimal value) {
        return Objects.requireNonNullElse(value, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
