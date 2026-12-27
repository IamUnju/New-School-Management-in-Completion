package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.students.application.port.StaffPort;
import com.schoolmanagement.students.application.dto.request.AttendanceRequest;
import com.schoolmanagement.students.application.dto.response.AttendanceRegisterResponse;
import com.schoolmanagement.students.application.dto.response.StudentAttendanceResponse;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import com.schoolmanagement.students.domain.model.AttendanceStatus;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentAttendance;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.repository.StudentAttendanceRepository;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.events.StudentAbsentEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Daily class register: one mark per student per day (PRESENT, ABSENT, LATE, EXCUSED). Saving is
 * idempotent; a StudentAbsentEvent is published only when a student newly becomes ABSENT that day.
 * Staff who cannot manage students (teachers) may only take the register of the class they are class teacher of.
 */
@Service
public class TakeAttendanceUseCase {

    private final StudentEnrollmentRepository enrollments;
    private final StudentAttendanceRepository attendance;
    private final SchoolStructurePort structure;
    private final StudentAccess access;
    private final StudentViews views;
    private final ApplicationEventPublisher events;
    private final StaffPort staff;
    private final Clock clock;

    public TakeAttendanceUseCase(StudentEnrollmentRepository enrollments, StudentAttendanceRepository attendance,
                                 SchoolStructurePort structure, StudentAccess access, StudentViews views,
                                 ApplicationEventPublisher events, StaffPort staff, Clock clock) {
        this.staff = staff;
        this.enrollments = enrollments;
        this.attendance = attendance;
        this.structure = structure;
        this.access = access;
        this.views = views;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AttendanceRegisterResponse register(UUID classId, LocalDate date) {
        SchoolStructurePort.ClassInfo schoolClass = requireClass(classId);
        LocalDate day = date == null ? LocalDate.now(clock) : date;
        List<StudentEnrollment> roll = enrollments.findActiveInClass(access.schoolId(), classId);
        return buildRegister(schoolClass, day, roll);
    }

    @Transactional
    public AttendanceRegisterResponse save(AttendanceRequest request) {
        SchoolStructurePort.ClassInfo schoolClass = requireClass(request.classId());
        requireClassTeacher(schoolClass);
        LocalDate today = LocalDate.now(clock);
        if (request.date().isAfter(today)) {
            throw new BusinessRuleViolationException("ATTENDANCE_FUTURE", "Attendance cannot be taken for a future date.");
        }
        SchoolStructurePort.YearInfo year = structure.findYear(schoolClass.academicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", schoolClass.academicYearId()));
        if (!year.contains(request.date())) {
            throw new BusinessRuleViolationException("ATTENDANCE_OUTSIDE_YEAR",
                    "The date is outside academic year " + year.name() + ".");
        }
        List<StudentEnrollment> roll = enrollments.findActiveInClass(access.schoolId(), schoolClass.id());
        Map<UUID, Student> inClass = roll.stream().map(StudentEnrollment::getStudent)
                .collect(Collectors.toMap(Student::getId, Function.identity()));
        Set<UUID> seen = new HashSet<>();
        for (AttendanceRequest.Entry entry : request.entries()) {
            if (!inClass.containsKey(entry.studentId())) {
                throw new BusinessRuleViolationException("STUDENT_NOT_IN_CLASS",
                        "A student in the register is not enrolled in " + schoolClass.name() + ".");
            }
            if (!seen.add(entry.studentId())) {
                throw new BusinessRuleViolationException("ATTENDANCE_DUPLICATE", "A student is listed twice.");
            }
        }
        Map<UUID, StudentAttendance> existing = attendance.findForStudentsOn(access.schoolId(), seen, request.date())
                .stream().collect(Collectors.toMap(a -> a.getStudent().getId(), Function.identity()));
        for (AttendanceRequest.Entry entry : request.entries()) {
            StudentAttendance mark = existing.get(entry.studentId());
            boolean becameAbsent;
            if (mark == null) {
                attendance.save(new StudentAttendance(inClass.get(entry.studentId()), schoolClass.id(), request.date(),
                        entry.status(), entry.remarks()));
                becameAbsent = entry.status() == AttendanceStatus.ABSENT;
            } else {
                becameAbsent = mark.mark(schoolClass.id(), entry.status(), entry.remarks());
            }
            if (becameAbsent) {
                events.publishEvent(new StudentAbsentEvent(access.schoolId(), entry.studentId(), schoolClass.id(),
                        request.date(), clock.instant()));
            }
        }
        attendance.flush();
        return buildRegister(schoolClass, request.date(), roll);
    }

    /** Attendance of one student; defaults to the current academic year up to today. */
    @Transactional(readOnly = true)
    public StudentAttendanceResponse forStudent(UUID studentId, LocalDate from, LocalDate to) {
        access.require(studentId);
        LocalDate today = LocalDate.now(clock);
        LocalDate end = to == null ? today : to;
        LocalDate start = from != null ? from : structure.currentYear().map(SchoolStructurePort.YearInfo::startDate)
                .orElse(end.minusDays(90));
        if (start.isAfter(end)) {
            throw new BusinessRuleViolationException("DATE_RANGE", "The start date is after the end date.");
        }
        List<StudentAttendance> days = attendance.findForStudentBetween(access.schoolId(), studentId, start, end);
        StudentViews.Names names = views.names();
        int present = count(days, AttendanceStatus.PRESENT);
        int absent = count(days, AttendanceStatus.ABSENT);
        int late = count(days, AttendanceStatus.LATE);
        int excused = count(days, AttendanceStatus.EXCUSED);
        int counted = present + absent + late;
        Double rate = counted == 0 ? null : Math.round((present + late) * 1000.0 / counted) / 10.0;
        return new StudentAttendanceResponse(start, end, present, absent, late, excused, rate, days.stream()
                .map(a -> new StudentAttendanceResponse.Day(a.getDate(), a.getStatus().name(), a.getRemarks(),
                        a.getClassId(), names.className(a.getClassId()))).toList());
    }

    /** Who may take this class's register: anyone who manages students, otherwise only its class teacher. */
    boolean mayTake(SchoolStructurePort.ClassInfo schoolClass) {
        AuthenticatedUser user = CurrentUser.find().orElse(null);
        if (user == null || user.hasPermission("STUDENT_MANAGE")) {
            return true;
        }
        return schoolClass.classTeacherId() != null
                && staff.employeeIdOfUser(user.userId()).map(schoolClass.classTeacherId()::equals).orElse(false);
    }

    private void requireClassTeacher(SchoolStructurePort.ClassInfo schoolClass) {
        if (!mayTake(schoolClass)) {
            throw new BusinessRuleViolationException("NOT_CLASS_TEACHER",
                    "Only the class teacher of " + schoolClass.name() + " can take its register.");
        }
    }

    private SchoolStructurePort.ClassInfo requireClass(UUID classId) {
        return structure.findClass(classId).orElseThrow(() -> new ResourceNotFoundException("Class", classId));
    }

    private AttendanceRegisterResponse buildRegister(SchoolStructurePort.ClassInfo schoolClass, LocalDate day,
                                                     List<StudentEnrollment> roll) {
        Set<UUID> ids = roll.stream().map(e -> e.getStudent().getId()).collect(Collectors.toSet());
        Map<UUID, StudentAttendance> marks = ids.isEmpty() ? Map.of()
                : attendance.findForStudentsOn(access.schoolId(), ids, day).stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), Function.identity()));
        List<AttendanceRegisterResponse.Entry> entries = roll.stream().map(e -> {
            Student s = e.getStudent();
            StudentAttendance mark = marks.get(s.getId());
            return new AttendanceRegisterResponse.Entry(s.getId(), s.getAdmissionNumber(), s.fullName(),
                    s.getGender() == null ? null : s.getGender().name(),
                    mark == null ? null : mark.getStatus().name(), mark == null ? null : mark.getRemarks());
        }).toList();
        List<StudentAttendance> values = List.copyOf(marks.values());
        AttendanceRegisterResponse.Counts counts = new AttendanceRegisterResponse.Counts(entries.size(),
                count(values, AttendanceStatus.PRESENT), count(values, AttendanceStatus.ABSENT),
                count(values, AttendanceStatus.LATE), count(values, AttendanceStatus.EXCUSED),
                entries.size() - values.size());
        return new AttendanceRegisterResponse(schoolClass.id(), schoolClass.name(), day, !marks.isEmpty(), mayTake(schoolClass),
                counts, entries);
    }

    private static int count(List<StudentAttendance> marks, AttendanceStatus status) {
        return (int) marks.stream().filter(a -> a.getStatus() == status).count();
    }
}
