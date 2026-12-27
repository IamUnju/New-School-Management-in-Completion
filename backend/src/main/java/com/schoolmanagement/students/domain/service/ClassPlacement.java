package com.schoolmanagement.students.domain.service;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Picks the class of the next year for a student: the class of the target grade level with the same
 * stream as the current class; otherwise the target grade's class with the fewest students.
 */
public final class ClassPlacement {

    /** A candidate class in the target year. */
    public record Candidate(UUID classId, UUID gradeLevelId, UUID streamId, String name, long enrolled) {
    }

    private ClassPlacement() {
    }

    public static Optional<Candidate> place(UUID targetGradeLevelId, UUID currentStreamId, List<Candidate> classesOfYear) {
        List<Candidate> sameGrade = classesOfYear.stream()
                .filter(c -> c.gradeLevelId().equals(targetGradeLevelId)).toList();
        if (currentStreamId != null) {
            Optional<Candidate> sameStream = sameGrade.stream()
                    .filter(c -> Objects.equals(c.streamId(), currentStreamId)).findFirst();
            if (sameStream.isPresent()) {
                return sameStream;
            }
        }
        return sameGrade.stream().min(Comparator.comparingLong(Candidate::enrolled).thenComparing(Candidate::name));
    }
}
