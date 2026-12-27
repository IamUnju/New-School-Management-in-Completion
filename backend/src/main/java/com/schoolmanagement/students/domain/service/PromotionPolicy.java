package com.schoolmanagement.students.domain.service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Year-end promotion rules: a promoted student moves to the next grade level by sequence number,
 * a repeater stays in the same grade level, and a student in the school's final grade level graduates.
 * Grade levels are school data (Baby Class → Form 6 by default), so nothing here is hardcoded.
 */
public final class PromotionPolicy {

    public enum Decision {
        PROMOTE,
        REPEAT,
        GRADUATE,
        WITHDRAW
    }

    /** A grade level with its promotion order. */
    public record Grade(UUID id, int sequenceNumber) {
    }

    private final List<Grade> grades;

    public PromotionPolicy(List<Grade> grades) {
        this.grades = grades.stream().sorted(Comparator.comparingInt(Grade::sequenceNumber)).toList();
    }

    /** The grade level after the given one, or empty when it is the final grade. */
    public Optional<Grade> nextGrade(UUID gradeLevelId) {
        for (int i = 0; i < grades.size(); i++) {
            if (grades.get(i).id().equals(gradeLevelId)) {
                return i + 1 < grades.size() ? Optional.of(grades.get(i + 1)) : Optional.empty();
            }
        }
        throw new IllegalArgumentException("Unknown grade level " + gradeLevelId);
    }

    public boolean isFinalGrade(UUID gradeLevelId) {
        return nextGrade(gradeLevelId).isEmpty();
    }

    /** Default decision when the user does not choose: graduate in the final grade, otherwise promote. */
    public Decision defaultDecision(UUID gradeLevelId) {
        return isFinalGrade(gradeLevelId) ? Decision.GRADUATE : Decision.PROMOTE;
    }

    /** The grade level a decision leads to; empty when the student leaves (graduates or withdraws). */
    public Optional<UUID> targetGrade(UUID gradeLevelId, Decision decision) {
        return switch (decision) {
            case PROMOTE -> Optional.of(nextGrade(gradeLevelId).orElseThrow(() ->
                    new IllegalArgumentException("The final grade level cannot be promoted; graduate instead"))
                    .id());
            case REPEAT -> Optional.of(gradeLevelId);
            case GRADUATE, WITHDRAW -> Optional.empty();
        };
    }
}
