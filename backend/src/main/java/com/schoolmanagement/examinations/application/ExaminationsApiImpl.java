package com.schoolmanagement.examinations.application;

import com.schoolmanagement.examinations.ExaminationsApi;
import com.schoolmanagement.examinations.domain.model.ExaminationNumber;
import com.schoolmanagement.examinations.domain.repository.ExaminationNumberRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class ExaminationsApiImpl implements ExaminationsApi {

    private final ExaminationRepository examinations;
    private final ExaminationNumberRepository numbers;
    private final com.schoolmanagement.examinations.domain.repository.ReportCardRepository reportCards;
    private final com.schoolmanagement.examinations.domain.repository.ExaminationScheduleRepository schedules;

    @Override
    public java.util.List<ScheduledPaper> schedulesBetween(java.time.LocalDate from, java.time.LocalDate to) {
        return schedules.findBetween(com.schoolmanagement.shared.security.tenant.TenantContext.requireSchoolId(), from, to).stream()
                .map(s -> {
                    var exam = s.getExaminationSubject().getExamination();
                    return new ScheduledPaper(s.getId(), exam.getId(), exam.getName(), exam.getAcademicYearId(), exam.getTermId(),
                            s.getClassId(), s.getExaminationSubject().getSubjectId(), s.getDate(), s.getStartTime(), s.getEndTime());
                }).toList();
    }

    ExaminationsApiImpl(ExaminationRepository examinations, ExaminationNumberRepository numbers,
                        com.schoolmanagement.examinations.domain.repository.ReportCardRepository reportCards,
                        com.schoolmanagement.examinations.domain.repository.ExaminationScheduleRepository schedules) {
        this.schedules = schedules;
        this.examinations = examinations;
        this.numbers = numbers;
        this.reportCards = reportCards;
    }

    @Override
    public java.util.List<PublishedResult> publishedReportCards(UUID examinationId) {
        return reportCards.findByExaminationId(examinationId).stream()
                .filter(com.schoolmanagement.examinations.domain.model.ReportCard::published)
                .map(c -> new PublishedResult(c.getId(), c.getStudentId(), c.getAverage(), c.getGrade(), c.getDivision(),
                        c.getClassPosition() == null ? null : c.getClassPosition().intValue(),
                        c.getClassSize() == null ? null : c.getClassSize().intValue()))
                .toList();
    }

    @Override
    public java.util.List<StudentExaminationNumber> examinationNumbersOf(UUID studentId) {
        return numbers.findByStudent(studentId).stream()
                .map(n -> new StudentExaminationNumber(n.getExamination().getId(), n.getExamination().getName(),
                        n.getExamination().getAcademicYearId(), n.getExamination().getTermId(),
                        n.getExamination().getStatus().name(), n.getNumber(), n.getStatus().name(), n.getIssuedAt()))
                .toList();
    }

    @Override
    public java.util.List<ResultHistory> publishedHistory(UUID studentId) {
        java.util.List<com.schoolmanagement.examinations.domain.model.ReportCard> cards = reportCards.findPublishedOfStudent(studentId);
        if (cards.isEmpty()) {
            return java.util.List.of();
        }
        java.util.Map<UUID, com.schoolmanagement.examinations.domain.model.Examination> exams = examinations
                .findAllById(cards.stream().map(com.schoolmanagement.examinations.domain.model.ReportCard::getExaminationId)
                        .collect(java.util.stream.Collectors.toSet()))
                .stream().collect(java.util.stream.Collectors.toMap(
                        com.schoolmanagement.examinations.domain.model.Examination::getId, java.util.function.Function.identity()));
        return cards.reversed().stream()
                .filter(c -> exams.containsKey(c.getExaminationId()))
                .map(c -> {
                    var exam = exams.get(c.getExaminationId());
                    return new ResultHistory(c.getId(), exam.getId(), exam.getName(), exam.getAcademicYearId(), exam.getTermId(),
                            gradingTypeOf(c), c.getAverage(), c.getGrade(), c.getTotalPoints(), c.getDivision(),
                            c.getClassPosition() == null ? null : c.getClassPosition().intValue(),
                            c.getClassSize() == null ? null : c.getClassSize().intValue(), c.getPublishedAt());
                })
                .toList();
    }

    /** Competency report cards (pre-primary) carry no average. */
    private static String gradingTypeOf(com.schoolmanagement.examinations.domain.model.ReportCard card) {
        return card.getAverage() == null ? "COMPETENCY" : "PERCENTAGE";
    }

    @Override
    public Optional<ExaminationSummary> findExamination(UUID examinationId) {
        return examinations.findById(examinationId).map(e -> new ExaminationSummary(e.getId(), e.getAcademicYearId(),
                e.getTermId(), e.getName(), e.getType().name(), e.getStatus().name()));
    }

    @Override
    public Optional<String> activeExaminationNumber(UUID examinationId, UUID studentId) {
        return numbers.findByExaminationIdAndStudentId(examinationId, studentId).filter(ExaminationNumber::isActive)
                .map(ExaminationNumber::getNumber);
    }
}
