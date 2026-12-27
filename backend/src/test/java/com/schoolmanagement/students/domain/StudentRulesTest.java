package com.schoolmanagement.students.domain;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.students.domain.model.AttendanceStatus;
import com.schoolmanagement.students.domain.model.EnrollmentStatus;
import com.schoolmanagement.students.domain.model.Gender;
import com.schoolmanagement.students.domain.model.Guardian;
import com.schoolmanagement.students.domain.model.Relationship;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentAttendance;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentGuardian;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StudentRulesTest {

    private static Student student() {
        return new Student("KIBO/2027/0001", new Student.PersonalDetails(" Neema ", "", "Mushi", Gender.FEMALE,
                LocalDate.of(2015, 3, 14), "Tanzanian"), LocalDate.of(2027, 1, 10));
    }

    private static Guardian guardian(String first) {
        Guardian guardian = new Guardian(new Guardian.Details(first, "Mushi", "0754 123 456", "Parent@Example.com", null, null));
        guardian.assignId();
        return guardian;
    }

    @Test
    void namesAreTrimmedAndBlankMiddleNameIsDropped() {
        Student s = student();
        assertThat(s.getFirstName()).isEqualTo("Neema");
        assertThat(s.getMiddleName()).isNull();
        assertThat(s.fullName()).isEqualTo("Neema Mushi");
    }

    @Test
    void birthDateCannotBeInTheFuture() {
        assertThatThrownBy(() -> new Student("X1", new Student.PersonalDetails("A", null, "B", null,
                com.schoolmanagement.shared.domain.SchoolTime.today().plusDays(2), null), null))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void guardianPhoneIsNormalisedAndEmailLowerCased() {
        Guardian g = guardian("Joseph");
        assertThat(g.getPhone()).isEqualTo("+255754123456");
        assertThat(g.getEmail()).isEqualTo("parent@example.com");
        assertThatThrownBy(() -> new Guardian(new Guardian.Details("A", "B", "12345", null, null, null)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void firstGuardianBecomesPrimaryContactAndCannotBeRemovedWhileOthersExist() {
        Student s = student();
        Guardian father = guardian("Joseph");
        Guardian mother = guardian("Rehema");
        StudentGuardian first = s.linkGuardian(father, Relationship.FATHER, true);
        StudentGuardian second = s.linkGuardian(mother, Relationship.MOTHER, false);
        assertThat(first.isPrimaryContact()).isTrue();
        assertThat(second.isPrimaryContact()).isFalse();

        assertThatThrownBy(() -> s.linkGuardian(father, Relationship.FATHER, false))
                .hasMessageContaining("already a guardian");
        assertThatThrownBy(() -> s.unlinkGuardian(father.getId()))
                .isInstanceOf(BusinessRuleViolationException.class);

        assertThat(s.clearPrimaryContact()).isTrue();
        second.makePrimary();
        s.unlinkGuardian(father.getId());
        assertThat(s.getGuardians()).containsExactly(second);
        assertThat(s.primaryContact()).contains(second);
    }

    @Test
    void enrollmentIsClosedOnceAndTransfersNeedAnActiveEnrollment() {
        Student s = student();
        UUID classA = UUID.randomUUID();
        StudentEnrollment e = new StudentEnrollment(s, UUID.randomUUID(), classA, false, LocalDate.of(2027, 1, 10));
        assertThatThrownBy(() -> e.moveToClass(classA)).hasMessageContaining("already in this class");
        e.close(EnrollmentStatus.PROMOTED);
        assertThat(e.isActive()).isFalse();
        assertThatThrownBy(() -> e.close(EnrollmentStatus.REPEATED)).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> e.moveToClass(UUID.randomUUID())).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void absenceIsReportedOnlyWhenTheStudentNewlyBecomesAbsent() {
        Student s = student();
        UUID classId = UUID.randomUUID();
        StudentAttendance mark = new StudentAttendance(s, classId, LocalDate.of(2027, 2, 1), AttendanceStatus.PRESENT, null);
        assertThat(mark.mark(classId, AttendanceStatus.ABSENT, "sick")).isTrue();
        assertThat(mark.mark(classId, AttendanceStatus.ABSENT, "sick")).isFalse();
        assertThat(mark.mark(classId, AttendanceStatus.LATE, null)).isFalse();
    }
}
