package com.schoolmanagement.core.domain.repository;

import com.schoolmanagement.core.domain.model.School;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Schools are the tenants themselves; platform queries span all schools (Super Administrator only). */
public interface SchoolRepository extends JpaRepository<School, UUID> {

    boolean existsByCode(String code);

    @Query("""
            select s from School s
            where (:q is null or lower(s.name) like :q or lower(s.code) like :q)
              and (:active is null or s.active = :active)
            """)
    Page<School> search(@Param("q") String likePattern, @Param("active") Boolean active, Pageable pageable);

    @Query("select s.id from School s where s.active = true order by s.code")
    List<UUID> findActiveIds();
}
