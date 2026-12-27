package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.application.dto.request.AddressRequest;
import com.schoolmanagement.students.application.dto.request.GuardianRequest;
import com.schoolmanagement.students.application.dto.response.ImportReportResponse;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import com.schoolmanagement.students.application.port.TabularFileReader;
import com.schoolmanagement.students.domain.model.Gender;
import com.schoolmanagement.students.domain.model.Relationship;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Bulk import of students with their guardian from Excel or CSV. Every row is validated first and a
 * report lists each problem by row and column; students are saved only when the whole file is valid
 * and the caller asked to commit (all-or-nothing, one transaction).
 */
@Service
public class ImportStudentsUseCase {

    public static final int MAX_ROWS = 2000;
    public static final List<String> COLUMNS = List.of("admission_number", "first_name", "middle_name", "last_name",
            "gender", "date_of_birth", "nationality", "admission_date", "class", "is_boarder", "region", "district",
            "ward", "address", "guardian_first_name", "guardian_last_name", "guardian_phone", "guardian_email",
            "guardian_relationship", "guardian_occupation");
    private static final List<String> REQUIRED = List.of("first_name", "last_name", "class", "guardian_first_name",
            "guardian_last_name", "guardian_phone");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("uuuu-MM-dd"), DateTimeFormatter.ofPattern("d/M/uuuu"),
            DateTimeFormatter.ofPattern("d-M-uuuu"), DateTimeFormatter.ofPattern("d.M.uuuu"));
    private static final Map<String, Gender> GENDERS = Map.of("m", Gender.MALE, "male", Gender.MALE, "me", Gender.MALE,
            "mvulana", Gender.MALE, "f", Gender.FEMALE, "female", Gender.FEMALE, "ke", Gender.FEMALE,
            "msichana", Gender.FEMALE);
    private static final Map<String, Relationship> RELATIONSHIPS_SW = Map.of("baba", Relationship.FATHER,
            "mama", Relationship.MOTHER, "mlezi", Relationship.GUARDIAN, "kaka", Relationship.BROTHER,
            "dada", Relationship.SISTER, "mjomba", Relationship.UNCLE, "shangazi", Relationship.AUNT,
            "babu", Relationship.GRANDPARENT, "bibi", Relationship.GRANDPARENT, "mfadhili", Relationship.SPONSOR);
    private static final Set<String> YES = Set.of("yes", "y", "true", "1", "ndiyo", "ndio", "boarder", "bweni");
    private static final Set<String> NO = Set.of("no", "n", "false", "0", "hapana", "day", "kutwa");

    private final TabularFileReader reader;
    private final AdmissionService admission;
    private final SchoolStructurePort structure;
    private final StudentRepository students;
    private final StudentEnrollmentRepository enrollments;
    private final Clock clock;

    public ImportStudentsUseCase(TabularFileReader reader, AdmissionService admission, SchoolStructurePort structure,
                                 StudentRepository students, StudentEnrollmentRepository enrollments, Clock clock) {
        this.reader = reader;
        this.admission = admission;
        this.structure = structure;
        this.students = students;
        this.enrollments = enrollments;
        this.clock = clock;
    }

    /** CSV template with the expected header and one example row. */
    public byte[] template() {
        String example = String.join(",", "", "Neema", "Amani", "Mushi", "F", "2015-03-14", "Tanzanian", "", "Standard 1A",
                "no", "Kilimanjaro", "Moshi", "Majengo", "", "Joseph", "Mushi", "0754123456", "", "FATHER", "Farmer");
        return ("﻿" + String.join(",", COLUMNS) + "\n" + example + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private record ParsedRow(int row, AdmissionService.Admission admission) {
    }

    @Transactional
    public ImportReportResponse run(InputStream content, String filename, UUID academicYearId, boolean commit) {
        List<Map<String, String>> rows = reader.read(content, filename, MAX_ROWS);
        UUID yearId = academicYearId != null ? academicYearId : structure.currentYear()
                .map(SchoolStructurePort.YearInfo::id)
                .orElseThrow(() -> new BusinessRuleViolationException("NO_CURRENT_YEAR",
                        "Set a current academic year (or choose a year) before importing."));
        SchoolStructurePort.YearInfo year = structure.findYear(yearId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", yearId));
        if (year.closed()) {
            throw new BusinessRuleViolationException("YEAR_CLOSED", "Academic year " + year.name() + " is closed.");
        }
        Map<String, SchoolStructurePort.ClassInfo> classesByName = structure.classesOfYear(yearId).stream()
                .filter(SchoolStructurePort.ClassInfo::active)
                .collect(Collectors.toMap(c -> key(c.name()), c -> c, (a, b) -> a));
        Map<UUID, Long> classCounts = new HashMap<>();
        for (Object[] row : enrollments.countActiveByClass(TenantContext.requireSchoolId(), yearId)) {
            classCounts.put((UUID) row[0], (Long) row[1]);
        }

        List<ImportReportResponse.RowError> errors = new ArrayList<>();
        if (rows.isEmpty()) {
            errors.add(new ImportReportResponse.RowError(1, null, "The file has no data rows."));
        }
        Set<String> fileNumbers = new HashSet<>();
        List<String> requestedNumbers = rows.stream().map(r -> r.get("admission_number")).filter(n -> n != null)
                .map(n -> n.toLowerCase(Locale.ROOT)).toList();
        Set<String> takenNumbers = requestedNumbers.isEmpty() ? Set.of()
                : new HashSet<>(students.findExistingAdmissionNumbers(requestedNumbers));
        List<ParsedRow> parsed = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            int rowNumber = i + 2;
            Map<String, String> row = rows.get(i);
            List<ImportReportResponse.RowError> rowErrors = new ArrayList<>();
            for (String column : REQUIRED) {
                if (!row.containsKey(column)) {
                    rowErrors.add(new ImportReportResponse.RowError(rowNumber, column, "Required."));
                }
            }
            String number = row.get("admission_number");
            if (number != null) {
                String lower = number.toLowerCase(Locale.ROOT);
                if (number.length() > 50 || !number.matches("^[A-Za-z0-9/_.-]+$")) {
                    rowErrors.add(error(rowNumber, "admission_number", "Use letters, digits and / _ . - (max 50)."));
                } else if (takenNumbers.contains(lower)) {
                    rowErrors.add(error(rowNumber, "admission_number", "Already used by another student."));
                } else if (!fileNumbers.add(lower)) {
                    rowErrors.add(error(rowNumber, "admission_number", "Appears more than once in the file."));
                }
            }
            SchoolStructurePort.ClassInfo schoolClass = null;
            if (row.containsKey("class")) {
                schoolClass = classesByName.get(key(row.get("class")));
                if (schoolClass == null) {
                    rowErrors.add(error(rowNumber, "class", "No active class '" + row.get("class") + "' in " + year.name() + "."));
                } else if (schoolClass.capacity() != null
                        && classCounts.merge(schoolClass.id(), 1L, Long::sum) > schoolClass.capacity()) {
                    rowErrors.add(error(rowNumber, "class", schoolClass.name() + " would exceed its capacity of "
                            + schoolClass.capacity() + "."));
                }
            }
            Gender gender = parseEnum(row, "gender", rowNumber, rowErrors, GENDERS, null);
            Relationship relationship = parseRelationship(row, rowNumber, rowErrors);
            LocalDate birth = parseDate(row, "date_of_birth", rowNumber, rowErrors);
            if (birth != null && birth.isAfter(LocalDate.now(clock))) {
                rowErrors.add(error(rowNumber, "date_of_birth", "Cannot be in the future."));
            }
            LocalDate admitted = parseDate(row, "admission_date", rowNumber, rowErrors);
            Boolean boarder = parseBoolean(row, rowNumber, rowErrors);
            if (row.containsKey("guardian_phone") && !PhoneNumbers.isValid(row.get("guardian_phone"))) {
                rowErrors.add(error(rowNumber, "guardian_phone", "Not a valid phone number."));
            }
            String email = row.get("guardian_email");
            if (email != null && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                rowErrors.add(error(rowNumber, "guardian_email", "Not a valid email address."));
            }
            for (String column : List.of("first_name", "middle_name", "last_name", "guardian_first_name",
                    "guardian_last_name", "nationality", "region", "district", "ward", "guardian_occupation")) {
                String value = row.get(column);
                if (value != null && value.length() > 100) {
                    rowErrors.add(error(rowNumber, column, "Longer than 100 characters."));
                }
            }
            if (rowErrors.isEmpty()) {
                GuardianRequest guardian = new GuardianRequest(row.get("guardian_first_name"), row.get("guardian_last_name"),
                        row.get("guardian_phone"), email, row.get("guardian_occupation"), null);
                parsed.add(new ParsedRow(rowNumber, new AdmissionService.Admission(
                        new Student.PersonalDetails(row.get("first_name"), row.get("middle_name"), row.get("last_name"),
                                gender, birth, row.get("nationality")),
                        admitted, number, schoolClass.id(), Boolean.TRUE.equals(boarder),
                        new AddressRequest(row.get("address"), row.get("region"), row.get("district"), row.get("ward")),
                        List.of(new AdmissionService.GuardianSpec(null, guardian, relationship, true, true)))));
            }
            errors.addAll(rowErrors);
        }

        if (!commit || !errors.isEmpty()) {
            return new ImportReportResponse(rows.size(), parsed.size(), false, 0, 0, 0, errors);
        }
        int created = 0;
        int guardiansCreated = 0;
        int guardiansReused = 0;
        for (ParsedRow row : parsed) {
            try {
                AdmissionService.Result result = admission.admit(row.admission());
                created++;
                guardiansCreated += result.guardiansCreated();
                guardiansReused += result.guardiansReused();
            } catch (BusinessRuleViolationException e) {
                throw new BusinessRuleViolationException("IMPORT_ROW_FAILED", "Row " + row.row() + ": " + e.getMessage()
                        + " Nothing was imported.");
            }
        }
        return new ImportReportResponse(rows.size(), parsed.size(), true, created, guardiansCreated, guardiansReused, List.of());
    }

    private static String key(String className) {
        return className.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static ImportReportResponse.RowError error(int row, String column, String message) {
        return new ImportReportResponse.RowError(row, column, message);
    }

    private static <T> T parseEnum(Map<String, String> row, String column, int rowNumber,
                                   List<ImportReportResponse.RowError> errors, Map<String, T> values, T fallback) {
        String raw = row.get(column);
        if (raw == null) {
            return fallback;
        }
        T value = values.get(raw.trim().toLowerCase(Locale.ROOT));
        if (value == null) {
            errors.add(error(rowNumber, column, "Unknown value '" + raw + "'."));
        }
        return value;
    }

    private static Relationship parseRelationship(Map<String, String> row, int rowNumber,
                                                  List<ImportReportResponse.RowError> errors) {
        String raw = row.get("guardian_relationship");
        if (raw == null) {
            return Relationship.GUARDIAN;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (Relationship r : Relationship.values()) {
            if (r.name().equals(normalized)) {
                return r;
            }
        }
        Relationship swahili = RELATIONSHIPS_SW.get(raw.trim().toLowerCase(Locale.ROOT));
        if (swahili == null) {
            errors.add(error(rowNumber, "guardian_relationship", "Unknown relationship '" + raw + "'."));
        }
        return swahili;
    }

    private static LocalDate parseDate(Map<String, String> row, String column, int rowNumber,
                                       List<ImportReportResponse.RowError> errors) {
        String raw = row.get(column);
        if (raw == null) {
            return null;
        }
        Optional<LocalDate> date = parseDate(raw.trim());
        if (date.isEmpty()) {
            errors.add(error(rowNumber, column, "Use a date like 2015-03-14 or 14/03/2015."));
        }
        return date.orElse(null);
    }

    static Optional<LocalDate> parseDate(String raw) {
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return Optional.of(LocalDate.parse(raw, format.withResolverStyle(ResolverStyle.STRICT)));
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        return Optional.empty();
    }

    private static Boolean parseBoolean(Map<String, String> row, int rowNumber, List<ImportReportResponse.RowError> errors) {
        String raw = row.get("is_boarder");
        if (raw == null) {
            return false;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (YES.contains(value)) {
            return true;
        }
        if (NO.contains(value)) {
            return false;
        }
        errors.add(error(rowNumber, "is_boarder", "Use yes or no."));
        return null;
    }
}
