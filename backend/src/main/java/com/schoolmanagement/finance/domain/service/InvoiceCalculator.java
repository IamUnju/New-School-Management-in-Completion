package com.schoolmanagement.finance.domain.service;

import com.schoolmanagement.finance.domain.model.AppliesTo;
import com.schoolmanagement.finance.domain.model.DiscountType;
import com.schoolmanagement.finance.domain.model.ScholarshipType;
import com.schoolmanagement.shared.domain.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Works out the lines of a student's invoice from the fee structure items for the term.
 * <ol>
 *   <li>Items are charged by their category's {@link AppliesTo}: ALL, BOARDERS (boarders only), DAY_SCHOLARS
 *       (day scholars only), OPTIONAL (only when the student subscribed).</li>
 *   <li>Discounts: a category discount applies to that charge; a whole-invoice discount (no category) applies to
 *       every charge (PERCENTAGE) or is spread over the charges in order (FIXED, per invoice).</li>
 *   <li>Scholarships then apply to what is left: FULL covers it all, PERCENTAGE a share, FIXED is spread.</li>
 * </ol>
 * A discount never exceeds its charge. Amounts are rounded to 2 decimals, half up.
 */
public final class InvoiceCalculator {

    private InvoiceCalculator() {
    }

    public record Charge(UUID categoryId, String categoryName, AppliesTo appliesTo, BigDecimal amount, LocalDate dueDate) {
    }

    /** {@code categoryId} null = the whole invoice. */
    public record Discount(UUID categoryId, DiscountType type, BigDecimal value) {
    }

    public record Award(ScholarshipType type, BigDecimal value) {
    }

    public record Line(UUID categoryId, String description, BigDecimal unitAmount, BigDecimal discountAmount) {
        public BigDecimal total() {
            return Money.subtract(unitAmount, discountAmount);
        }
    }

    public record Result(List<Line> lines, BigDecimal total, BigDecimal discountTotal, LocalDate dueDate) {
        public boolean isEmpty() {
            return lines.isEmpty();
        }
    }

    public static Result calculate(Collection<Charge> charges, boolean boarder, Set<UUID> subscribedCategoryIds,
                                   Collection<Discount> discounts, Collection<Award> scholarships) {
        List<Charge> billed = charges.stream()
                .filter(c -> c.appliesTo().charges(boarder, subscribedCategoryIds.contains(c.categoryId())))
                .filter(c -> c.amount() != null && c.amount().signum() > 0)
                .sorted(Comparator.comparing(Charge::categoryName))
                .toList();
        List<BigDecimal> unit = new ArrayList<>(billed.stream().map(c -> Money.normalize(c.amount())).toList());
        List<BigDecimal> discount = new ArrayList<>(billed.stream().map(c -> Money.ZERO).toList());

        for (Discount d : discounts) {
            if (d.categoryId() != null) {
                for (int i = 0; i < billed.size(); i++) {
                    if (billed.get(i).categoryId().equals(d.categoryId())) {
                        BigDecimal value = d.type() == DiscountType.PERCENTAGE ? share(unit.get(i), d.value()) : Money.normalize(d.value());
                        add(discount, unit, i, value);
                    }
                }
            } else if (d.type() == DiscountType.PERCENTAGE) {
                for (int i = 0; i < billed.size(); i++) {
                    add(discount, unit, i, share(unit.get(i), d.value()));
                }
            } else {
                spread(discount, unit, Money.normalize(d.value()));
            }
        }
        for (Award award : scholarships) {
            switch (award.type()) {
                case FULL -> {
                    for (int i = 0; i < billed.size(); i++) {
                        discount.set(i, unit.get(i));
                    }
                }
                case PERCENTAGE -> {
                    for (int i = 0; i < billed.size(); i++) {
                        add(discount, unit, i, share(Money.subtract(unit.get(i), discount.get(i)), award.value()));
                    }
                }
                case FIXED -> spread(discount, unit, Money.normalize(award.value()));
            }
        }

        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < billed.size(); i++) {
            lines.add(new Line(billed.get(i).categoryId(), billed.get(i).categoryName(), unit.get(i), discount.get(i)));
        }
        LocalDate due = billed.stream().map(Charge::dueDate).filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(null);
        return new Result(lines, Money.sum(lines.stream().map(Line::total).toList()),
                Money.sum(discount), due);
    }

    private static BigDecimal share(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(Money.HUNDRED, Money.SCALE, RoundingMode.HALF_UP);
    }

    /** Adds to the line's discount, capped at the charge. */
    private static void add(List<BigDecimal> discount, List<BigDecimal> unit, int i, BigDecimal value) {
        discount.set(i, Money.min(Money.add(discount.get(i), value), unit.get(i)));
    }

    /** Spreads a fixed amount over the lines in order, never more than what is left on a line. */
    private static void spread(List<BigDecimal> discount, List<BigDecimal> unit, BigDecimal amount) {
        BigDecimal left = amount;
        for (int i = 0; i < unit.size() && left.signum() > 0; i++) {
            BigDecimal room = Money.subtract(unit.get(i), discount.get(i));
            BigDecimal take = Money.min(room, left);
            discount.set(i, Money.add(discount.get(i), take));
            left = Money.subtract(left, take);
        }
    }
}
