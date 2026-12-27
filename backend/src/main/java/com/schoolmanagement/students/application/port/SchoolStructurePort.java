package com.schoolmanagement.students.application.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Academic structure of the current school (implemented with the core module's public API). */
public interface SchoolStructurePort {

    String schoolCode();

    Optional<YearInfo> currentYear();

    Optional<YearInfo> findYear(UUID academicYearId);

    Optional<ClassInfo> findClass(UUID classId);

    List<ClassInfo> classesOfYear(UUID academicYearId);

    /** Grade levels in promotion order (sequence number). */
    List<GradeInfo> gradesInOrder();

    record YearInfo(UUID id, String name, LocalDate startDate, LocalDate endDate, String status, boolean current) {
        public boolean closed() {
            return "CLOSED".equals(status);
        }

        public boolean contains(LocalDate date) {
            return !date.isBefore(startDate) && !date.isAfter(endDate);
        }
    }

    record ClassInfo(UUID id, String name, UUID academicYearId, UUID gradeLevelId, UUID streamId, Integer capacity,
                     String status, UUID classTeacherId) {
        public boolean active() {
            return "ACTIVE".equals(status);
        }
    }

    record GradeInfo(UUID id, String name, String code, int sequenceNumber, String levelCode) {
    }
}
