package com.schoolmanagement.examinations.domain;

import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import com.schoolmanagement.examinations.domain.model.ExaminationType;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClearanceRuleTest {

    private final UUID form2 = UUID.randomUUID();
    private final UUID form4 = UUID.randomUUID();

    private Examination exam() {
        Examination exam = new Examination(UUID.randomUUID(), UUID.randomUUID(), "Terminal", ExaminationType.TERMINAL, null, null);
        exam.replaceRules(List.of(new Examination.RuleSpec(null, Money.of(100), true),
                new Examination.RuleSpec(form4, Money.of(75), false)));
        return exam;
    }

    @Test
    void gradeSpecificRuleWinsOverTheGeneralRule() {
        Examination exam = exam();
        assertThat(exam.ruleFor(form4).orElseThrow().getMinimumPercentPaid()).isEqualByComparingTo("75");
        assertThat(exam.ruleFor(form2).orElseThrow().isGeneral()).isTrue();
    }

    @Test
    void arrearsCountOnlyWhenTheRuleSaysSo() {
        Examination exam = exam();
        // term fees 80% paid, but with arrears only 60%
        assertThat(exam.ruleFor(form4).orElseThrow().isSatisfiedBy(Money.of(80), Money.of(60))).isTrue();
        assertThat(exam.ruleFor(form2).orElseThrow().isSatisfiedBy(Money.of(100), Money.of(60))).isFalse();
        assertThat(exam.ruleFor(form2).orElseThrow().isSatisfiedBy(Money.of(100), Money.of(100))).isTrue();
    }

    @Test
    void withoutAGeneralRuleOtherGradesHaveNoRule() {
        Examination exam = new Examination(UUID.randomUUID(), UUID.randomUUID(), "Mock", ExaminationType.MOCK, null, null);
        exam.replaceRules(List.of(new Examination.RuleSpec(form4, Money.of(50), true)));
        assertThat(exam.ruleFor(form2)).isEmpty();
    }

    @Test
    void duplicateRulesAndInvalidPercentagesAreRejected() {
        Examination exam = exam();
        assertThatThrownBy(() -> exam.replaceRules(List.of(new Examination.RuleSpec(null, Money.of(50), true),
                new Examination.RuleSpec(null, Money.of(60), true)))).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> exam.replaceRules(List.of(new Examination.RuleSpec(form2, Money.of(101), true))))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void statusMovesOneStepAtATimeAndNumbersAreIssuedOnlyWhileOpen() {
        Examination exam = exam();
        assertThat(exam.issuesNumbers()).isFalse();
        assertThatThrownBy(() -> exam.moveTo(ExaminationStatus.IN_PROGRESS)).isInstanceOf(BusinessRuleViolationException.class);
        exam.moveTo(ExaminationStatus.REGISTRATION_OPEN);
        assertThat(exam.issuesNumbers()).isTrue();
        exam.moveTo(ExaminationStatus.IN_PROGRESS);
        assertThat(exam.issuesNumbers()).isTrue();
        exam.moveTo(ExaminationStatus.MARKING);
        assertThat(exam.issuesNumbers()).isFalse();
    }
}
