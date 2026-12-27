package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.AssessmentType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface AssessmentTypeRepository extends JpaRepository<AssessmentType, UUID> {

    @EntityGraph(attributePaths = "weights")
    @Query("select t from AssessmentType t order by t.mainExamination, t.name")
    List<AssessmentType> findAllWithWeights();

    Optional<AssessmentType> findByCode(String code);

    boolean existsByCode(String code);
}
