package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.FeeStructure;
import com.schoolmanagement.finance.domain.model.FeeStructureStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface FeeStructureRepository extends JpaRepository<FeeStructure, UUID> {

    @EntityGraph(attributePaths = "items")
    @Query("select s from FeeStructure s where s.academicYearId = :yearId order by s.name")
    List<FeeStructure> findByYear(@Param("yearId") UUID academicYearId);

    @EntityGraph(attributePaths = "items")
    @Query("select s from FeeStructure s where s.id = :id")
    Optional<FeeStructure> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = "items")
    @Query("""
            select s from FeeStructure s
            where s.academicYearId = :yearId and s.gradeLevelId = :gradeId and s.status = :status
            """)
    List<FeeStructure> findByYearGradeAndStatus(@Param("yearId") UUID academicYearId, @Param("gradeId") UUID gradeLevelId,
                                                @Param("status") FeeStructureStatus status);

    @EntityGraph(attributePaths = "items")
    @Query("select s from FeeStructure s where s.academicYearId = :yearId and s.status = 'ACTIVE'")
    List<FeeStructure> findActiveOfYear(@Param("yearId") UUID academicYearId);
}
