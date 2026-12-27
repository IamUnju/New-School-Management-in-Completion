package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.LeaveRequest;
import com.schoolmanagement.hr.domain.model.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {

    @EntityGraph(attributePaths = "leaveType")
    @Query("""
            select r from LeaveRequest r
            where (:status is null or r.status = :status) and (:employeeId is null or r.employeeId = :employeeId)
            """)
    Page<LeaveRequest> search(@Param("status") LeaveStatus status, @Param("employeeId") UUID employeeId, Pageable pageable);

    @EntityGraph(attributePaths = "leaveType")
    @Query("select r from LeaveRequest r where r.employeeId = :employeeId order by r.startDate desc")
    List<LeaveRequest> findOfEmployee(@Param("employeeId") UUID employeeId);

    /** Requests that overlap [from, to]. */
    @EntityGraph(attributePaths = "leaveType")
    @Query("select r from LeaveRequest r where r.startDate <= :to and r.endDate >= :from")
    List<LeaveRequest> findOverlapping(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @EntityGraph(attributePaths = "leaveType")
    @Query("""
            select r from LeaveRequest r
            where r.employeeId = :employeeId and r.startDate <= :to and r.endDate >= :from
            """)
    List<LeaveRequest> findOverlappingOfEmployee(@Param("employeeId") UUID employeeId, @Param("from") LocalDate from,
                                                 @Param("to") LocalDate to);
}
