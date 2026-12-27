package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select a from Account a order by a.code")
    List<Account> findAllOrdered();
}
