package com.schoolmanagement.finance.domain;

import com.schoolmanagement.finance.domain.model.AppliesTo;
import com.schoolmanagement.finance.domain.model.DiscountType;
import com.schoolmanagement.finance.domain.model.ScholarshipType;
import com.schoolmanagement.finance.domain.service.InvoiceCalculator;
import com.schoolmanagement.finance.domain.service.InvoiceCalculator.Award;
import com.schoolmanagement.finance.domain.service.InvoiceCalculator.Charge;
import com.schoolmanagement.finance.domain.service.InvoiceCalculator.Discount;
import com.schoolmanagement.shared.domain.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceCalculatorTest {

    private static final UUID TUITION = UUID.randomUUID();
    private static final UUID BOARDING = UUID.randomUUID();
    private static final UUID DAY = UUID.randomUUID();
    private static final UUID TRANSPORT = UUID.randomUUID();

    private static final List<Charge> CHARGES = List.of(
            new Charge(TUITION, "Tuition", AppliesTo.ALL, Money.of(500_000), LocalDate.of(2027, 2, 1)),
            new Charge(BOARDING, "Boarding", AppliesTo.BOARDERS, Money.of(300_000), LocalDate.of(2027, 1, 20)),
            new Charge(DAY, "Day meals", AppliesTo.DAY_SCHOLARS, Money.of(50_000), null),
            new Charge(TRANSPORT, "Transport", AppliesTo.OPTIONAL, Money.of(80_000), null));

    @Test
    void dayScholarPaysAllAndDayScholarCharges() {
        var r = InvoiceCalculator.calculate(CHARGES, false, Set.of(), List.of(), List.of());
        assertThat(r.lines()).extracting(InvoiceCalculator.Line::categoryId).containsExactlyInAnyOrder(TUITION, DAY);
        assertThat(r.total()).isEqualByComparingTo("550000");
        assertThat(r.dueDate()).isEqualTo(LocalDate.of(2027, 2, 1));
    }

    @Test
    void boarderPaysBoardingAndSubscribedOptionalFees() {
        var r = InvoiceCalculator.calculate(CHARGES, true, Set.of(TRANSPORT), List.of(), List.of());
        assertThat(r.lines()).extracting(InvoiceCalculator.Line::categoryId).containsExactlyInAnyOrder(TUITION, BOARDING, TRANSPORT);
        assertThat(r.total()).isEqualByComparingTo("880000");
        assertThat(r.dueDate()).isEqualTo(LocalDate.of(2027, 1, 20));
    }

    @Test
    void categoryPercentageDiscountAppliesToThatChargeOnly() {
        var r = InvoiceCalculator.calculate(CHARGES, false, Set.of(),
                List.of(new Discount(TUITION, DiscountType.PERCENTAGE, Money.of(10))), List.of());
        assertThat(line(r, TUITION).discountAmount()).isEqualByComparingTo("50000");
        assertThat(line(r, DAY).discountAmount()).isEqualByComparingTo("0");
        assertThat(r.total()).isEqualByComparingTo("500000");
        assertThat(r.discountTotal()).isEqualByComparingTo("50000");
    }

    @Test
    void wholeInvoiceFixedDiscountIsSpreadAndNeverExceedsTheCharges() {
        var r = InvoiceCalculator.calculate(CHARGES, false, Set.of(),
                List.of(new Discount(null, DiscountType.FIXED, Money.of(1_000_000))), List.of());
        assertThat(r.total()).isEqualByComparingTo("0");
        r.lines().forEach(l -> assertThat(l.discountAmount()).isEqualByComparingTo(l.unitAmount()));
    }

    @Test
    void scholarshipAppliesAfterDiscounts() {
        var r = InvoiceCalculator.calculate(List.of(CHARGES.get(0)), false, Set.of(),
                List.of(new Discount(null, DiscountType.PERCENTAGE, Money.of(20))),
                List.of(new Award(ScholarshipType.PERCENTAGE, Money.of(50))));
        // 500,000 − 20% = 400,000; scholarship 50% of 400,000 = 200,000
        assertThat(r.total()).isEqualByComparingTo("200000");
    }

    @Test
    void fullScholarshipCoversEverything() {
        var r = InvoiceCalculator.calculate(CHARGES, true, Set.of(TRANSPORT), List.of(), List.of(new Award(ScholarshipType.FULL, null)));
        assertThat(r.total()).isEqualByComparingTo("0");
        assertThat(r.lines()).hasSize(3);
    }

    @Test
    void percentagesRoundHalfUpToTwoDecimals() {
        var r = InvoiceCalculator.calculate(List.of(new Charge(TUITION, "Tuition", AppliesTo.ALL, Money.of("333.33"), null)),
                false, Set.of(), List.of(new Discount(TUITION, DiscountType.PERCENTAGE, Money.of("12.5"))), List.of());
        assertThat(line(r, TUITION).discountAmount()).isEqualByComparingTo("41.67");
        assertThat(r.total()).isEqualByComparingTo("291.66");
    }

    @Test
    void zeroChargesAreLeftOut() {
        var r = InvoiceCalculator.calculate(List.of(new Charge(TUITION, "Tuition", AppliesTo.ALL, Money.ZERO, null)),
                false, Set.of(), List.of(), List.of());
        assertThat(r.isEmpty()).isTrue();
    }

    private static InvoiceCalculator.Line line(InvoiceCalculator.Result r, UUID category) {
        return r.lines().stream().filter(l -> l.categoryId().equals(category)).findFirst().orElseThrow();
    }
}
