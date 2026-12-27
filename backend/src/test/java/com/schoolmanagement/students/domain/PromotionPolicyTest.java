package com.schoolmanagement.students.domain;

import com.schoolmanagement.students.domain.service.ClassPlacement;
import com.schoolmanagement.students.domain.service.PromotionPolicy;
import com.schoolmanagement.students.domain.service.PromotionPolicy.Decision;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PromotionPolicyTest {

    private final UUID baby = UUID.randomUUID();
    private final UUID std7 = UUID.randomUUID();
    private final UUID form1 = UUID.randomUUID();
    private final UUID form6 = UUID.randomUUID();
    // deliberately unordered input: the policy orders by sequence number
    private final PromotionPolicy policy = new PromotionPolicy(List.of(
            new PromotionPolicy.Grade(form1, 10), new PromotionPolicy.Grade(baby, 1),
            new PromotionPolicy.Grade(form6, 15), new PromotionPolicy.Grade(std7, 9)));

    @Test
    void promotesToTheNextGradeBySequence() {
        assertThat(policy.nextGrade(baby).map(PromotionPolicy.Grade::id)).contains(std7);
        assertThat(policy.nextGrade(std7).map(PromotionPolicy.Grade::id)).contains(form1);
        assertThat(policy.targetGrade(std7, Decision.PROMOTE)).contains(form1);
    }

    @Test
    void finalGradeGraduatesByDefault() {
        assertThat(policy.isFinalGrade(form6)).isTrue();
        assertThat(policy.defaultDecision(form6)).isEqualTo(Decision.GRADUATE);
        assertThat(policy.defaultDecision(form1)).isEqualTo(Decision.PROMOTE);
        assertThat(policy.targetGrade(form6, Decision.GRADUATE)).isEmpty();
        assertThatThrownBy(() -> policy.targetGrade(form6, Decision.PROMOTE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void repeatersStayInTheirGradeAndWithdrawalsLeave() {
        assertThat(policy.targetGrade(form1, Decision.REPEAT)).contains(form1);
        assertThat(policy.targetGrade(form1, Decision.WITHDRAW)).isEmpty();
    }

    @Test
    void unknownGradeIsRejected() {
        assertThatThrownBy(() -> policy.nextGrade(UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void placementPrefersTheSameStreamThenTheEmptiestClass() {
        UUID streamA = UUID.randomUUID();
        UUID streamB = UUID.randomUUID();
        ClassPlacement.Candidate f1a = new ClassPlacement.Candidate(UUID.randomUUID(), form1, streamA, "Form 1A", 40);
        ClassPlacement.Candidate f1b = new ClassPlacement.Candidate(UUID.randomUUID(), form1, streamB, "Form 1B", 12);
        ClassPlacement.Candidate f6a = new ClassPlacement.Candidate(UUID.randomUUID(), form6, streamA, "Form 6A", 0);
        List<ClassPlacement.Candidate> classes = List.of(f1a, f1b, f6a);

        assertThat(ClassPlacement.place(form1, streamA, classes)).contains(f1a);
        assertThat(ClassPlacement.place(form1, UUID.randomUUID(), classes)).contains(f1b);
        assertThat(ClassPlacement.place(form1, null, classes)).contains(f1b);
        assertThat(ClassPlacement.place(std7, streamA, classes)).isEmpty();
    }
}
