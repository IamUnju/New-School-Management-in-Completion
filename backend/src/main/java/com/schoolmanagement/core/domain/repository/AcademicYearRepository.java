package com.schoolmanagement.core.domain.repository;

import com.schoolmanagement.core.domain.model.AcademicTerm;
import com.schoolmanagement.core.domain.model.AcademicYear;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered (AcademicYear is school-owned). Terms are reached through their year. */
public interface AcademicYearRepository extends JpaRepository<AcademicYear, UUID> {

    @EntityGraph(attributePaths = "terms")
    List<AcademicYear> findAllByOrderByStartDateDesc();

    @EntityGraph(attributePaths = "terms")
    @Query("select y from AcademicYear y where y.id = :id")
    Optional<AcademicYear> findWithTerms(@Param("id") UUID id);

    @EntityGraph(attributePaths = "terms")
    Optional<AcademicYear> findByCurrentTrue();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    /** The year of a term, tenant-filtered through the year. */
    @EntityGraph(attributePaths = "terms")
    @Query("select y from AcademicYear y where y.id = (select t.academicYear.id from AcademicTerm t where t.id = :termId)")
    Optional<AcademicYear> findByTermId(@Param("termId") UUID termId);

    default Optional<AcademicTerm> findTerm(UUID termId) {
        return findByTermId(termId).flatMap(year -> year.getTerms().stream()
                .filter(term -> term.getId().equals(termId)).findFirst());
    }
}
