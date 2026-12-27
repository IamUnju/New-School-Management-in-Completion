package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.StudentFeeAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered (except the native lookup used by unauthenticated payment callbacks). */
public interface StudentFeeAccountRepository extends JpaRepository<StudentFeeAccount, UUID> {

    Optional<StudentFeeAccount> findByStudentId(UUID studentId);

    List<StudentFeeAccount> findByStudentIdIn(Collection<UUID> studentIds);

    Optional<StudentFeeAccount> findByControlNumber(String controlNumber);

    /** SELECT ... FOR UPDATE: serialises payments, allocations and invoicing of one student. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from StudentFeeAccount a where a.studentId = :studentId")
    Optional<StudentFeeAccount> lockByStudentId(@Param("studentId") UUID studentId);

    /**
     * The school of a control number, for payment callbacks that arrive without a signed-in user (no tenant yet).
     * Native SQL, so the tenant filter does not apply; the caller then works inside that school.
     */
    @Query(value = "select cast(school_id as varchar) from finance.student_fee_accounts where upper(control_number) = upper(:controlNumber)",
            nativeQuery = true)
    Optional<String> findSchoolIdOfControlNumber(@Param("controlNumber") String controlNumber);

    /**
     * Creates the account unless the student already has one. If another transaction is creating it at the same
     * time, PostgreSQL waits for it and then does nothing, so concurrent first payments never fail.
     *
     * @return 1 when created, 0 when it already existed
     */
    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            insert into finance.student_fee_accounts (account_id, school_id, student_id, currency_code, control_number, account_status)
            values (:id, :schoolId, :studentId, :currency, :controlNumber, 'ACTIVE')
            on conflict (student_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId,
                       @Param("currency") String currency, @Param("controlNumber") String controlNumber);
}
