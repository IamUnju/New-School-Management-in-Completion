package com.schoolmanagement.examinations.domain;

import com.schoolmanagement.examinations.domain.model.Assessment;
import com.schoolmanagement.examinations.domain.model.AssessmentType;
import com.schoolmanagement.examinations.domain.model.CommentType;
import com.schoolmanagement.examinations.domain.model.MarkStatus;
import com.schoolmanagement.examinations.domain.model.ReportCard;
import com.schoolmanagement.examinations.domain.model.ReportCardStatus;
import com.schoolmanagement.examinations.domain.model.StudentAssessment;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Draft → submit marks, assessment rules, report card approval and publication. */
class MarkRulesTest {

    static final OffsetDateTime NOW = OffsetDateTime.parse("2027-03-01T10:00:00+03:00");

    static Assessment test(String max) {
        AssessmentType type = new AssessmentType("TEST", "Test", new BigDecimal("20"), false);
        return new Assessment(UUID.randomUUID(), UUID.randomUUID(), type, null, new Assessment.Details("Quiz 1", null,
                LocalDate.of(2027, 3, 1), null, new BigDecimal(max), null, false), null, UUID.randomUUID(), NOW);
    }

    @Test
    void marksMustLieBetweenZeroAndTheMaximum() {
        Assessment quiz = test("50");
        StudentAssessment row = new StudentAssessment(quiz, UUID.randomUUID(), NOW);
        assertThatThrownBy(() -> row.record(MarkStatus.DRAFT, new BigDecimal("50.5"), null, null, null, null, NOW))
                .isInstanceOf(BusinessRuleViolationException.class).hasMessageContaining("between 0 and 50");
        assertThatThrownBy(() -> row.record(MarkStatus.DRAFT, new BigDecimal("-1"), null, null, null, null, NOW))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> row.record(MarkStatus.SUBMITTED, new BigDecimal("10"), null, null, null, null, NOW))
                .hasMessageContaining("whole sheet");
        row.record(MarkStatus.DRAFT, new BigDecimal("50"), null, " good ", null, null, NOW);
        assertThat(row.counts()).isFalse(); // drafts never count
        row.submit(NOW);
        assertThat(row.getStatus()).isEqualTo(MarkStatus.SUBMITTED);
        assertThat(row.counts()).isTrue();
        assertThat(row.getTeacherComment()).isEqualTo("good");
        row.reopen();
        assertThat(row.getStatus()).isEqualTo(MarkStatus.DRAFT);
    }

    @Test
    void absentAndExemptNeverCountAndAnEmptyDraftCannotBeSubmitted() {
        Assessment quiz = test("20");
        StudentAssessment absent = new StudentAssessment(quiz, UUID.randomUUID(), NOW);
        absent.record(MarkStatus.ABSENT, new BigDecimal("15"), null, null, null, null, NOW);
        assertThat(absent.getMarksObtained()).isNull();
        absent.submit(NOW);
        assertThat(absent.getStatus()).isEqualTo(MarkStatus.ABSENT);
        assertThat(absent.counts()).isFalse();
        StudentAssessment empty = new StudentAssessment(quiz, UUID.randomUUID(), NOW);
        assertThatThrownBy(() -> empty.submit(NOW)).hasMessageContaining("Absent / Exempt");
    }

    @Test
    void assessmentRules() {
        Assessment quiz = test("20");
        assertThatThrownBy(() -> quiz.update(quiz.getAssessmentType(), new Assessment.Details("Quiz", null,
                LocalDate.of(2027, 3, 5), LocalDate.of(2027, 3, 1), new BigDecimal("20"), null, true)))
                .hasMessageContaining("due date");
        assertThatThrownBy(() -> quiz.update(quiz.getAssessmentType(), new Assessment.Details("Quiz", null, null, null,
                BigDecimal.ZERO, null, false))).hasMessageContaining("more than 0");
        quiz.marksSubmitted(UUID.randomUUID(), NOW);
        assertThatThrownBy(() -> quiz.update(quiz.getAssessmentType(), new Assessment.Details("Quiz", null, null, null,
                new BigDecimal("30"), null, false))).hasMessageContaining("reopen");
        assertThat(quiz.open()).isFalse();
        quiz.publish();
        assertThatThrownBy(quiz::publish).isInstanceOf(BusinessRuleViolationException.class);
        AssessmentType terminal = new AssessmentType("TERMINAL", "Terminal", new BigDecimal("50"), true);
        Assessment paper = new Assessment(UUID.randomUUID(), UUID.randomUUID(), terminal, UUID.randomUUID(),
                new Assessment.Details("Terminal – Maths", null, null, null, new BigDecimal("100"), null, false), null, null, NOW);
        assertThat(paper.isExaminationPaper()).isTrue();
        assertThatThrownBy(() -> paper.update(terminal, new Assessment.Details("x", null, null, null, new BigDecimal("100"),
                null, true))).hasMessageContaining("online submissions");
    }

    @Test
    void assessmentTypeWeightsPerLevelFallBackToTheDefault() {
        UUID oLevel = UUID.randomUUID();
        UUID primary = UUID.randomUUID();
        AssessmentType test = new AssessmentType("test", "Test", new BigDecimal("20"), false);
        assertThat(test.getCode()).isEqualTo("TEST");
        test.replaceWeights(Map.of(oLevel, new BigDecimal("30")));
        assertThat(test.weightFor(oLevel)).isEqualByComparingTo("30");
        assertThat(test.weightFor(primary)).isEqualByComparingTo("20");
        assertThatThrownBy(() -> test.replaceWeights(Map.of(oLevel, new BigDecimal("101")))).hasMessageContaining("between 0 and 100");
        assertThatThrownBy(() -> new AssessmentType("a b", "Bad", null, false)).hasMessageContaining("code");
    }

    @Test
    void reportCardsAreApprovedBeforeTheyArePublishedAndThenFreeze() {
        ReportCard card = new ReportCard(UUID.randomUUID(), UUID.randomUUID());
        ReportCard.Values values = new ReportCard.Values(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("76.43"), "A",
                null, null, 2, 1, 2, 1, 3, 40, 2);
        card.computed(values, NOW);
        assertThatThrownBy(() -> card.publish(NOW)).hasMessageContaining("approved");
        card.reject("Maths marks look wrong");
        assertThat(card.getStatus()).isEqualTo(ReportCardStatus.REJECTED);
        assertThatThrownBy(() -> card.approve(UUID.randomUUID(), NOW)).isInstanceOf(BusinessRuleViolationException.class);
        card.computed(values, NOW); // recomputed after correction: back to draft
        assertThat(card.getRejectionReason()).isNull();
        card.comment(CommentType.CLASS_TEACHER, null, "Hard working", null, UUID.randomUUID(), NOW);
        card.comment(CommentType.CLASS_TEACHER, null, "Very hard working", null, UUID.randomUUID(), NOW);
        assertThat(card.getComments()).hasSize(1);
        assertThat(card.commentOf(CommentType.CLASS_TEACHER)).contains("Very hard working");
        assertThatThrownBy(() -> card.comment(CommentType.SUBJECT_TEACHER, null, "x", null, null, NOW)).hasMessageContaining("subject");
        card.approve(UUID.randomUUID(), NOW);
        card.publish(NOW);
        assertThat(card.published()).isTrue();
        assertThatThrownBy(() -> card.computed(values, NOW)).hasMessageContaining("Published");
        assertThatThrownBy(() -> card.comment(CommentType.HEAD_TEACHER, null, "x", null, null, NOW)).hasMessageContaining("Published");
    }
}
