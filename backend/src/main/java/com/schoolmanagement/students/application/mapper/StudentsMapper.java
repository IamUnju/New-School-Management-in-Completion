package com.schoolmanagement.students.application.mapper;

import com.schoolmanagement.students.StudentsApi;
import com.schoolmanagement.students.application.dto.response.AddressResponse;
import com.schoolmanagement.students.application.dto.response.DisciplinaryRecordResponse;
import com.schoolmanagement.students.application.dto.response.DocumentResponse;
import com.schoolmanagement.students.application.dto.response.GuardianLinkResponse;
import com.schoolmanagement.students.application.dto.response.GuardianResponse;
import com.schoolmanagement.students.application.dto.response.MedicalRecordResponse;
import com.schoolmanagement.students.domain.model.DisciplinaryRecord;
import com.schoolmanagement.students.domain.model.Guardian;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentAddress;
import com.schoolmanagement.students.domain.model.StudentDocument;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentGuardian;
import com.schoolmanagement.students.domain.model.StudentMedicalRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface StudentsMapper {

    @Mapping(target = "hasPortalAccount", expression = "java(guardian.getUserId() != null)")
    GuardianResponse toResponse(Guardian guardian, long studentCount);

    @Mapping(target = "linkId", source = "id")
    @Mapping(target = "guardianId", source = "guardian.id")
    @Mapping(target = "firstName", source = "guardian.firstName")
    @Mapping(target = "lastName", source = "guardian.lastName")
    @Mapping(target = "phone", source = "guardian.phone")
    @Mapping(target = "email", source = "guardian.email")
    @Mapping(target = "occupation", source = "guardian.occupation")
    @Mapping(target = "address", source = "guardian.address")
    @Mapping(target = "hasPortalAccount", expression = "java(link.getGuardian().getUserId() != null)")
    GuardianLinkResponse toResponse(StudentGuardian link);

    AddressResponse toResponse(StudentAddress address);

    @Mapping(target = "fileName", expression = "java(document.fileName())")
    DocumentResponse toResponse(StudentDocument document);

    MedicalRecordResponse toResponse(StudentMedicalRecord record);

    DisciplinaryRecordResponse toResponse(DisciplinaryRecord record);

    @Mapping(target = "fullName", expression = "java(student.fullName())")
    StudentsApi.StudentSummary toSummary(Student student);

    @Mapping(target = "enrollmentId", source = "id")
    @Mapping(target = "studentId", source = "student.id")
    StudentsApi.EnrollmentSummary toSummary(StudentEnrollment enrollment);

    @Mapping(target = "guardianId", source = "guardian.id")
    @Mapping(target = "fullName", expression = "java(link.getGuardian().fullName())")
    @Mapping(target = "phone", source = "guardian.phone")
    @Mapping(target = "email", source = "guardian.email")
    @Mapping(target = "userId", source = "guardian.userId")
    StudentsApi.GuardianContact toContact(StudentGuardian link);
}
