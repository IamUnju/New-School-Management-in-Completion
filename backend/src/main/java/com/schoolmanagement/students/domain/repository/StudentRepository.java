package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.Student;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered: only students of the current school are ever returned (also by id). */
public interface StudentRepository extends JpaRepository<Student, UUID>, JpaSpecificationExecutor<Student> {

    @EntityGraph(attributePaths = {"guardians", "guardians.guardian"})
    @Query("select s from Student s where s.id = :id")
    Optional<Student> findWithGuardians(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"guardians", "guardians.guardian"})
    @Query("select s from Student s where s.id in :ids")
    List<Student> findAllWithGuardians(@Param("ids") Collection<UUID> ids);

    boolean existsByAdmissionNumberIgnoreCase(String admissionNumber);

    Optional<Student> findByUserId(UUID userId);

    @Query("select lower(s.admissionNumber) from Student s where lower(s.admissionNumber) in :numbers")
    List<String> findExistingAdmissionNumbers(@Param("numbers") Collection<String> lowerCaseNumbers);

    /** Students linked to a guardian (siblings), through the link table. */
    @Query("select sg.student from StudentGuardian sg where sg.guardian.id = :guardianId order by sg.student.firstName")
    List<Student> findByGuardian(@Param("guardianId") UUID guardianId);

    /** Children of a parent portal account. */
    @Query("select sg.student.id from StudentGuardian sg where sg.guardian.userId = :userId")
    List<UUID> findIdsByGuardianUser(@Param("userId") UUID userId);

    /** Ownership rule of the parent portal: the student is linked to a guardian who signs in with this account. */
    @Query("""
            select count(sg) > 0 from StudentGuardian sg
            where sg.student.id = :studentId and sg.guardian.userId = :userId
            """)
    boolean isGuardianUserOf(@Param("studentId") UUID studentId, @Param("userId") UUID userId);

    @Query("select count(s) > 0 from Student s where s.id = :studentId and s.userId = :userId")
    boolean isStudentUser(@Param("studentId") UUID studentId, @Param("userId") UUID userId);

    @Query("""
            select s from Student s
            where lower(s.firstName) like :q or lower(s.lastName) like :q
               or lower(concat(s.firstName, ' ', s.lastName)) like :q or lower(s.admissionNumber) like :q
            order by s.firstName, s.lastName
            """)
    List<Student> searchByNameOrNumber(@Param("q") String like, org.springframework.data.domain.Pageable pageable);
}
