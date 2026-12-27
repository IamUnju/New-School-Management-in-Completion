package com.schoolmanagement.students.infrastructure.adapter;

import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.authorization.PortalAccess;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Ownership rule of the portals: parents reach their own children, students themselves. */
class StudentOwnershipCheckTest {

    private final StudentRepository students = mock(StudentRepository.class);
    private final StudentOwnershipCheck check = new StudentOwnershipCheck(students);
    private final UUID child = UUID.randomUUID();
    private final AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), "parent", UUID.randomUUID(), Set.of("Parent"),
            Set.of(PortalAccess.PARENT_PERMISSION), false);

    @Test
    void handlesStudents() {
        assertThat(check.targetType()).isEqualTo("STUDENT");
    }

    @Test
    void parentReachesOnlyLinkedChildren() {
        when(students.isGuardianUserOf(child, user.userId())).thenReturn(true);
        assertThat(check.canAccess(user, child, PortalAccess.PARENT_PERMISSION)).isTrue();
        assertThat(check.canAccess(user, UUID.randomUUID(), PortalAccess.PARENT_PERMISSION)).isFalse();
    }

    @Test
    void studentReachesOnlyThemself() {
        when(students.isStudentUser(child, user.userId())).thenReturn(true);
        assertThat(check.canAccess(user, child, PortalAccess.STUDENT_PERMISSION)).isTrue();
        assertThat(check.canAccess(user, UUID.randomUUID(), PortalAccess.STUDENT_PERMISSION)).isFalse();
    }

    @Test
    void staffPermissionsAreSchoolWide() {
        assertThat(check.canAccess(user, child, "STUDENT_VIEW")).isTrue();
        verifyNoInteractions(students);
    }
}
