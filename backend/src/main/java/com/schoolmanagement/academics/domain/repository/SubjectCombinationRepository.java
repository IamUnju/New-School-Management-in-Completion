package com.schoolmanagement.academics.domain.repository;

import com.schoolmanagement.academics.domain.model.SubjectCombination;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface SubjectCombinationRepository extends JpaRepository<SubjectCombination, UUID> {

    @EntityGraph(attributePaths = {"subjects", "subjects.subject"})
    List<SubjectCombination> findAllByOrderByCodeAsc();

    @EntityGraph(attributePaths = {"subjects", "subjects.subject"})
    @Query("select c from SubjectCombination c where c.id = :id")
    Optional<SubjectCombination> findDetailed(@Param("id") UUID id);

    boolean existsByCode(String code);
}
