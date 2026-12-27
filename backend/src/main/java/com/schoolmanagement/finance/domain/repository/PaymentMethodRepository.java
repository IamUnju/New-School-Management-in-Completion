package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Global reference data (not tenant-owned). */
public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, UUID> {

    List<PaymentMethod> findByActiveTrueOrderByNameAsc();

    Optional<PaymentMethod> findByCode(String code);
}
