package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.application.dto.request.DisciplinaryRecordRequest;
import com.schoolmanagement.students.application.dto.request.MedicalRecordRequest;
import com.schoolmanagement.students.application.dto.response.DisciplinaryRecordResponse;
import com.schoolmanagement.students.application.dto.response.MedicalRecordResponse;
import com.schoolmanagement.students.application.mapper.StudentsMapper;
import com.schoolmanagement.students.domain.model.DisciplinaryRecord;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentMedicalRecord;
import com.schoolmanagement.students.domain.repository.DisciplinaryRecordRepository;
import com.schoolmanagement.students.domain.repository.StudentMedicalRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Medical and disciplinary records of a student. */
@Service
public class ManageStudentRecordsUseCase {

    private final StudentAccess access;
    private final StudentMedicalRecordRepository medical;
    private final DisciplinaryRecordRepository discipline;
    private final StudentsMapper mapper;

    public ManageStudentRecordsUseCase(StudentAccess access, StudentMedicalRecordRepository medical,
                                       DisciplinaryRecordRepository discipline, StudentsMapper mapper) {
        this.access = access;
        this.medical = medical;
        this.discipline = discipline;
        this.mapper = mapper;
    }

    // ---- medical

    @Transactional(readOnly = true)
    public List<MedicalRecordResponse> medicalRecords(UUID studentId) {
        access.require(studentId);
        return medical.findForStudent(access.schoolId(), studentId).stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public MedicalRecordResponse addMedical(UUID studentId, MedicalRecordRequest request) {
        Student student = access.require(studentId);
        return mapper.toResponse(medical.save(new StudentMedicalRecord(student, request.recordType(), request.description())));
    }

    @Transactional
    public MedicalRecordResponse updateMedical(UUID studentId, UUID recordId, MedicalRecordRequest request) {
        StudentMedicalRecord record = medicalRecord(studentId, recordId);
        record.update(request.recordType(), request.description());
        return mapper.toResponse(record);
    }

    @Transactional
    public void deleteMedical(UUID studentId, UUID recordId) {
        medical.delete(medicalRecord(studentId, recordId));
    }

    private StudentMedicalRecord medicalRecord(UUID studentId, UUID recordId) {
        access.require(studentId);
        return medical.findOne(access.schoolId(), studentId, recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Medical record", recordId));
    }

    // ---- discipline

    @Transactional(readOnly = true)
    public List<DisciplinaryRecordResponse> disciplinaryRecords(UUID studentId) {
        access.require(studentId);
        return discipline.findForStudent(access.schoolId(), studentId).stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public DisciplinaryRecordResponse addDisciplinary(UUID studentId, DisciplinaryRecordRequest request) {
        Student student = access.require(studentId);
        return mapper.toResponse(discipline.save(new DisciplinaryRecord(student, request.incidentDate(),
                request.description(), request.actionTaken())));
    }

    @Transactional
    public DisciplinaryRecordResponse updateDisciplinary(UUID studentId, UUID recordId, DisciplinaryRecordRequest request) {
        DisciplinaryRecord record = disciplinaryRecord(studentId, recordId);
        record.update(request.incidentDate(), request.description(), request.actionTaken());
        return mapper.toResponse(record);
    }

    @Transactional
    public void deleteDisciplinary(UUID studentId, UUID recordId) {
        discipline.delete(disciplinaryRecord(studentId, recordId));
    }

    private DisciplinaryRecord disciplinaryRecord(UUID studentId, UUID recordId) {
        access.require(studentId);
        return discipline.findOne(access.schoolId(), studentId, recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Disciplinary record", recordId));
    }
}
