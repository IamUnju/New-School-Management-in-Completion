package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.ExpensePayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface ExpensePaymentRepository extends JpaRepository<ExpensePayment, UUID> {

    @Query("select p from ExpensePayment p where p.expenseId = :expenseId order by p.date, p.createdAt")
    List<ExpensePayment> findByExpense(@Param("expenseId") UUID expenseId);

    @Query("select p from ExpensePayment p where p.expenseId in :ids")
    List<ExpensePayment> findByExpenses(@Param("ids") Collection<UUID> ids);

    @Query("select coalesce(sum(p.amount), 0) from ExpensePayment p where p.expenseId = :expenseId")
    BigDecimal totalPaid(@Param("expenseId") UUID expenseId);
}
