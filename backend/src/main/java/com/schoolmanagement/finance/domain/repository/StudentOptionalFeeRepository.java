package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.StudentOptionalFee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface StudentOptionalFeeRepository extends JpaRepository<StudentOptionalFee, UUID> {

    List<StudentOptionalFee> findByStudentIdAndAcademicYearId(UUID studentId, UUID academicYearId);

    List<StudentOptionalFee> findByAcademicYearIdAndStudentIdIn(UUID academicYearId, Collection<UUID> studentIds);

    List<StudentOptionalFee> findByStudentId(UUID studentId);

    boolean existsByStudentIdAndCategoryIdAndAcademicYearId(UUID studentId, UUID categoryId, UUID academicYearId);
}
