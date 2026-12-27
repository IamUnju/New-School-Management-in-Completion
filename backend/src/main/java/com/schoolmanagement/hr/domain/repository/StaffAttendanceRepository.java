package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.StaffAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface StaffAttendanceRepository extends JpaRepository<StaffAttendance, UUID> {

    List<StaffAttendance> findByDate(LocalDate date);

    @Query("select a from StaffAttendance a where a.date between :from and :to")
    List<StaffAttendance> findBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select a from StaffAttendance a where a.employeeId = :employeeId and a.date between :from and :to order by a.date")
    List<StaffAttendance> findOfEmployee(@Param("employeeId") UUID employeeId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
