package com.schoolmanagement.core.domain.repository;

import com.schoolmanagement.core.domain.model.EducationLevel;
import com.schoolmanagement.core.domain.model.GradeLevel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. Grade levels are reached through their education level. */
public interface EducationLevelRepository extends JpaRepository<EducationLevel, UUID> {

    @EntityGraph(attributePaths = "gradeLevels")
    List<EducationLevel> findAllByOrderBySequenceNumberAsc();

    @EntityGraph(attributePaths = "gradeLevels")
    @Query("select l from EducationLevel l where l.id = :id")
    Optional<EducationLevel> findWithGrades(@Param("id") UUID id);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = "gradeLevels")
    @Query("select l from EducationLevel l where l.id = (select g.level.id from GradeLevel g where g.id = :gradeId)")
    Optional<EducationLevel> findByGradeLevelId(@Param("gradeId") UUID gradeId);

    default Optional<GradeLevel> findGradeLevel(UUID gradeLevelId) {
        return findByGradeLevelId(gradeLevelId).flatMap(level -> level.getGradeLevels().stream()
                .filter(grade -> grade.getId().equals(gradeLevelId)).findFirst());
    }

    /** All grade levels of the current school, in promotion order. */
    default List<GradeLevel> findAllGradeLevelsOrdered() {
        return findAllByOrderBySequenceNumberAsc().stream().flatMap(level -> level.getGradeLevels().stream())
                .sorted(Comparator.comparingInt(GradeLevel::getSequenceNumber)).toList();
    }
}
