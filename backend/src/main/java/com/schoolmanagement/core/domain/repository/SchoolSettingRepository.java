package com.schoolmanagement.core.domain.repository;

import com.schoolmanagement.core.domain.model.SchoolSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SchoolSettingRepository extends JpaRepository<SchoolSetting, UUID> {

    List<SchoolSetting> findAllByOrderByKeyAsc();

    Optional<SchoolSetting> findByKey(String key);
}
