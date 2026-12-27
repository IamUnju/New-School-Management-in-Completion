package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.ExaminationSubject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Callers load the (tenant-filtered) examination first. */
public interface ExaminationSubjectRepository extends JpaRepository<ExaminationSubject, UUID> {

    @Query("select s from ExaminationSubject s where s.examination.id = :examinationId")
    List<ExaminationSubject> findByExamination(@Param("examinationId") UUID examinationId);
}
