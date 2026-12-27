package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.Guardian;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface GuardianRepository extends JpaRepository<Guardian, UUID> {

    @Query("""
            select g from Guardian g
            where :q = '' or lower(g.firstName) like :q or lower(g.lastName) like :q
               or lower(concat(g.firstName, ' ', g.lastName)) like :q or g.phone like :q
            """)
    Page<Guardian> search(@Param("q") String likeOrEmpty, Pageable pageable);

    List<Guardian> findByPhoneOrderByFirstNameAsc(String phone);

    List<Guardian> findByPhoneIn(Collection<String> phones);

    @Query("select count(sg) from StudentGuardian sg where sg.guardian.id = :guardianId")
    long countStudents(@Param("guardianId") UUID guardianId);
}
