package com.schoolmanagement.core.domain;

import com.schoolmanagement.core.domain.model.SchoolClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ClassNamingTest {

    @ParameterizedTest
    @CsvSource({
            "Form 1, A, Form 1A",
            "Standard 7, B, Standard 7B",
            "Baby Class, A, Baby Class A",
            "Middle Class, B, Middle Class B",
            "Form 1, Blue, Form 1 Blue",
    })
    void defaultClassNames(String grade, String stream, String expected) {
        assertThat(SchoolClass.defaultName(grade, stream)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"Form 5, Form 5"})
    void withoutStreamTheGradeNameIsUsed(String grade, String expected) {
        assertThat(SchoolClass.defaultName(grade, null)).isEqualTo(expected);
    }
}
