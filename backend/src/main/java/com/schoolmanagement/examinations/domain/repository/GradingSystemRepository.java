package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.GradingSystem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface GradingSystemRepository extends JpaRepository<GradingSystem, UUID> {

    @EntityGraph(attributePaths = {"gradeScales", "divisionScales"})
    @Query("select g from GradingSystem g where g.active = true")
    List<GradingSystem> findActive();

    @EntityGraph(attributePaths = {"gradeScales", "divisionScales"})
    @Query("select g from GradingSystem g where g.id = :id")
    Optional<GradingSystem> findDetailed(@Param("id") UUID id);

    boolean existsByLevelIdAndActiveTrue(UUID levelId);
}
