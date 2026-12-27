package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.FeeInvoice;
import com.schoolmanagement.finance.domain.model.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface FeeInvoiceRepository extends JpaRepository<FeeInvoice, UUID> {

    @EntityGraph(attributePaths = "items")
    @Query("select i from FeeInvoice i where i.id = :id")
    Optional<FeeInvoice> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = "items")
    @Query("select i from FeeInvoice i where i.studentId = :studentId order by i.invoiceDate, i.invoiceNumber")
    List<FeeInvoice> findByStudent(@Param("studentId") UUID studentId);

    @Query("""
            select i from FeeInvoice i
            where i.studentId = :studentId and i.status in ('ISSUED', 'PARTIALLY_PAID')
            order by i.invoiceDate, i.invoiceNumber
            """)
    List<FeeInvoice> findOpenOfStudent(@Param("studentId") UUID studentId);

    @Query("""
            select i from FeeInvoice i
            where (:yearId is null or i.academicYearId = :yearId)
              and (:termId is null or i.termId = :termId)
              and (:status is null or i.status = :status)
              and (:noStudentFilter = true or i.studentId in :studentIds)
              and (:q = '' or lower(i.invoiceNumber) like :q)
            """)
    Page<FeeInvoice> search(@Param("yearId") UUID academicYearId, @Param("termId") UUID termId,
                            @Param("status") InvoiceStatus status, @Param("noStudentFilter") boolean noStudentFilter,
                            @Param("studentIds") Collection<UUID> studentIds, @Param("q") String likeOrEmpty,
                            Pageable pageable);

    @Query("""
            select i.studentId from FeeInvoice i
            where i.academicYearId = :yearId and i.termId = :termId and i.status <> 'CANCELLED'
            """)
    List<UUID> studentsInvoicedForTerm(@Param("yearId") UUID academicYearId, @Param("termId") UUID termId);

    @Query("select i.studentId from FeeInvoice i where i.academicYearId = :yearId and i.status <> 'CANCELLED'")
    List<UUID> studentsInvoicedInYear(@Param("yearId") UUID academicYearId);

    boolean existsByStudentIdAndAcademicYearIdAndTermIdAndStatusNot(UUID studentId, UUID academicYearId, UUID termId,
                                                                    InvoiceStatus status);

    boolean existsByStudentIdAndAcademicYearIdAndStatusNot(UUID studentId, UUID academicYearId, InvoiceStatus status);

    List<FeeInvoice> findByStudentIdInAndStatusNot(Collection<UUID> studentIds, InvoiceStatus status);
}
