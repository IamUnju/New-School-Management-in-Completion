package com.schoolmanagement.timetable.domain.repository;

import com.schoolmanagement.timetable.domain.model.RoomAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RoomAvailabilityRepository extends JpaRepository<RoomAvailability, UUID> {

    @Query("""
            select a from RoomAvailability a join fetch a.period p
            where p.schoolId = :schoolId and (:classroomId is null or a.classroomId = :classroomId)
            """)
    List<RoomAvailability> findForSchool(@Param("schoolId") UUID schoolId, @Param("classroomId") UUID classroomId);
}
