package com.schoolmanagement.academics.domain.repository;

import com.schoolmanagement.academics.domain.model.ClassSubject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Class subjects have no school_id: every query restricts to the school through the subject. */
public interface ClassSubjectRepository extends JpaRepository<ClassSubject, UUID> {

    @Query("""
            select cs from ClassSubject cs join fetch cs.subject s
            where cs.id = :id and s.schoolId = :schoolId
            """)
    Optional<ClassSubject> findOne(@Param("schoolId") UUID schoolId, @Param("id") UUID id);

    @Query("""
            select cs from ClassSubject cs join fetch cs.subject s
            where s.schoolId = :schoolId and cs.academicYearId = :yearId
              and (:classId is null or cs.classId = :classId)
            order by s.name
            """)
    List<ClassSubject> findForYear(@Param("schoolId") UUID schoolId, @Param("yearId") UUID academicYearId,
                                   @Param("classId") UUID classId);

    @Query("""
            select cs from ClassSubject cs join fetch cs.subject s
            where s.schoolId = :schoolId and cs.classId in :classIds
            """)
    List<ClassSubject> findForClasses(@Param("schoolId") UUID schoolId, @Param("classIds") Collection<UUID> classIds);

    @Query("""
            select count(cs) > 0 from ClassSubject cs
            where cs.classId = :classId and cs.subject.id = :subjectId and cs.academicYearId = :yearId
            """)
    boolean exists(@Param("classId") UUID classId, @Param("subjectId") UUID subjectId, @Param("yearId") UUID yearId);
}
