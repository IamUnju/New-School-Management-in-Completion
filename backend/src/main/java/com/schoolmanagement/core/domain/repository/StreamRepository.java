package com.schoolmanagement.core.domain.repository;

import com.schoolmanagement.core.domain.model.Stream;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StreamRepository extends JpaRepository<Stream, UUID> {

    List<Stream> findAllByOrderByCodeAsc();

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, UUID id);
}
