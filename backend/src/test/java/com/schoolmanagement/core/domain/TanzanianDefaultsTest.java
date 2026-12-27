package com.schoolmanagement.core.domain;

import com.schoolmanagement.core.domain.service.TanzanianDefaults;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TanzanianDefaultsTest {

    @Test
    void coversBabyClassToForm6InPromotionOrder() {
        List<String> grades = TanzanianDefaults.LEVELS.stream().flatMap(l -> l.grades().stream())
                .map(TanzanianDefaults.GradeDefinition::name).toList();
        assertThat(grades).containsExactly("Baby Class", "Middle Class", "Standard 1", "Standard 2", "Standard 3",
                "Standard 4", "Standard 5", "Standard 6", "Standard 7", "Form 1", "Form 2", "Form 3", "Form 4",
                "Form 5", "Form 6");
        List<Integer> sequences = TanzanianDefaults.LEVELS.stream().flatMap(l -> l.grades().stream())
                .map(TanzanianDefaults.GradeDefinition::sequence).toList();
        assertThat(sequences).isSorted().doesNotHaveDuplicates().hasSize(15);
    }

    @Test
    void gradeCodesAreUniqueAndShort() {
        List<String> codes = TanzanianDefaults.LEVELS.stream().flatMap(l -> l.grades().stream())
                .map(TanzanianDefaults.GradeDefinition::code).toList();
        assertThat(codes).doesNotHaveDuplicates().allMatch(code -> code.matches("[A-Z0-9]{2,6}"));
    }

    @Test
    void selectsOnlyOfferedLevels() {
        assertThat(TanzanianDefaults.select(Set.of(TanzanianDefaults.O_LEVEL, TanzanianDefaults.A_LEVEL)))
                .extracting(TanzanianDefaults.LevelDefinition::code).containsExactly("O_LEVEL", "A_LEVEL");
    }
}
