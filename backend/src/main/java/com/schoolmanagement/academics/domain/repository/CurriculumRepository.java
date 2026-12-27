package com.schoolmanagement.academics.domain.repository;

import com.schoolmanagement.academics.domain.model.Curriculum;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface CurriculumRepository extends JpaRepository<Curriculum, UUID> {

    @EntityGraph(attributePaths = "levels")
    List<Curriculum> findAllByOrderByNameAsc();

    @Query("select distinct c from Curriculum c left join fetch c.levels left join fetch c.subjects s left join fetch s.subject where c.id = :id")
    Optional<Curriculum> findDetailed(@Param("id") UUID id);

    Optional<Curriculum> findByCode(String code);

    boolean existsByCode(String code);
}
