package com.schoolmanagement.core.domain.repository;

import com.schoolmanagement.core.domain.model.SchoolClass;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, UUID> {

    @EntityGraph(attributePaths = {"gradeLevel", "stream", "academicYear"})
    @Query("""
            select c from SchoolClass c
            where (:yearId is null or c.academicYear.id = :yearId)
              and (:gradeLevelId is null or c.gradeLevel.id = :gradeLevelId)
            order by c.gradeLevel.sequenceNumber, c.name
            """)
    List<SchoolClass> search(@Param("yearId") UUID academicYearId, @Param("gradeLevelId") UUID gradeLevelId);

    @Query("""
            select count(c) > 0 from SchoolClass c
            where c.academicYear.id = :yearId and c.gradeLevel.id = :gradeLevelId
              and ((:streamId is null and c.stream is null) or c.stream.id = :streamId)
            """)
    boolean existsFor(@Param("yearId") UUID yearId, @Param("gradeLevelId") UUID gradeLevelId,
                      @Param("streamId") UUID streamId);
}
