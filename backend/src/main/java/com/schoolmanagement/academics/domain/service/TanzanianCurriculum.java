package com.schoolmanagement.academics.domain.service;

import com.schoolmanagement.academics.domain.model.CombinationSubjectType;
import com.schoolmanagement.academics.domain.model.SubjectCategory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Default subjects, weekly loads and A-Level combinations for a Tanzanian school (Baby Class → Form 6).
 * Schools change all of this afterwards; nothing here is used as a rule, only as a starting point.
 */
public final class TanzanianCurriculum {

    public static final String CURRICULUM_CODE = "TZ-NC";
    public static final String CURRICULUM_NAME = "Tanzania National Curriculum";

    /**
     * @param levels            education level codes the subject is taught in
     * @param electiveIn        levels where the subject is optional (not compulsory for every student)
     * @param periodsPerWeek    default weekly periods
     * @param doublePeriods     default double lessons per week
     * @param roomType          room type needed (core RoomType name) or null
     */
    public record SubjectDefinition(String code, String name, SubjectCategory category, Set<String> levels,
                                    Set<String> electiveIn, int periodsPerWeek, int doublePeriods, String roomType) {
    }

    public record CombinationDefinition(String code, String name, Map<String, CombinationSubjectType> subjects) {
    }

    private static final Set<String> PRE = Set.of("PRE_PRIMARY");
    private static final Set<String> PRI = Set.of("PRIMARY");
    private static final Set<String> OL = Set.of("O_LEVEL");
    private static final Set<String> AL = Set.of("A_LEVEL");
    private static final Set<String> PRI_OL_AL = Set.of("PRIMARY", "O_LEVEL", "A_LEVEL");
    private static final Set<String> OL_AL = Set.of("O_LEVEL", "A_LEVEL");

    public static final List<SubjectDefinition> SUBJECTS = List.of(
            // pre-primary activity areas
            new SubjectDefinition("LIT", "Literacy (Kusoma na Kuandika)", SubjectCategory.EARLY_YEARS, PRE, Set.of(), 6, 0, null),
            new SubjectDefinition("NUM", "Numeracy (Kuhesabu)", SubjectCategory.EARLY_YEARS, PRE, Set.of(), 5, 0, null),
            new SubjectDefinition("HEA", "Health and Environment", SubjectCategory.EARLY_YEARS, PRE, Set.of(), 3, 0, null),
            new SubjectDefinition("ART", "Arts and Creativity", SubjectCategory.EARLY_YEARS, PRE, Set.of(), 3, 0, null),
            new SubjectDefinition("SOC", "Social Relations", SubjectCategory.EARLY_YEARS, PRE, Set.of(), 3, 0, null),
            // primary, secondary
            new SubjectDefinition("KIS", "Kiswahili", SubjectCategory.LANGUAGE, PRI_OL_AL, Set.of("A_LEVEL"), 5, 0, null),
            new SubjectDefinition("ENG", "English", SubjectCategory.LANGUAGE, PRI_OL_AL, Set.of("A_LEVEL"), 5, 0, null),
            new SubjectDefinition("MAT", "Mathematics", SubjectCategory.MATHEMATICS, PRI, Set.of(), 6, 0, null),
            new SubjectDefinition("SCT", "Science and Technology", SubjectCategory.SCIENCE, PRI, Set.of(), 4, 0, null),
            new SubjectDefinition("SST", "Social Studies", SubjectCategory.ARTS, PRI, Set.of(), 3, 0, null),
            new SubjectDefinition("CME", "Civic and Moral Education", SubjectCategory.CORE, PRI, Set.of(), 2, 0, null),
            new SubjectDefinition("VSK", "Vocational Skills", SubjectCategory.PRACTICAL, PRI, Set.of(), 2, 0, null),
            new SubjectDefinition("CIV", "Civics", SubjectCategory.CORE, OL, Set.of(), 2, 0, null),
            new SubjectDefinition("HIS", "History", SubjectCategory.ARTS, OL_AL, Set.of("A_LEVEL"), 3, 0, null),
            new SubjectDefinition("GEO", "Geography", SubjectCategory.ARTS, OL_AL, Set.of("A_LEVEL"), 3, 0, null),
            new SubjectDefinition("BMA", "Basic Mathematics", SubjectCategory.MATHEMATICS, OL, Set.of(), 5, 0, null),
            new SubjectDefinition("BIO", "Biology", SubjectCategory.SCIENCE, OL_AL, Set.of("A_LEVEL"), 4, 1, "LAB"),
            new SubjectDefinition("CHE", "Chemistry", SubjectCategory.SCIENCE, OL_AL, Set.of("A_LEVEL"), 4, 1, "LAB"),
            new SubjectDefinition("PHY", "Physics", SubjectCategory.SCIENCE, OL_AL, Set.of("A_LEVEL"), 4, 1, "LAB"),
            new SubjectDefinition("COM", "Commerce", SubjectCategory.BUSINESS, OL, OL, 3, 0, null),
            new SubjectDefinition("BKP", "Book-keeping", SubjectCategory.BUSINESS, OL, OL, 3, 0, null),
            new SubjectDefinition("CST", "Computer Studies", SubjectCategory.TECHNICAL, OL, OL, 3, 1, "COMPUTER_LAB"),
            new SubjectDefinition("LIT-E", "Literature in English", SubjectCategory.LANGUAGE, OL_AL, OL_AL, 3, 0, null),
            new SubjectDefinition("BK", "Bible Knowledge", SubjectCategory.RELIGION, OL, OL, 2, 0, null),
            new SubjectDefinition("IK", "Islamic Knowledge", SubjectCategory.RELIGION, OL, OL, 2, 0, null),
            new SubjectDefinition("AGR", "Agriculture", SubjectCategory.PRACTICAL, OL, OL, 3, 0, null),
            // advanced level
            new SubjectDefinition("GS", "General Studies", SubjectCategory.CORE, AL, Set.of(), 2, 0, null),
            new SubjectDefinition("BAM", "Basic Applied Mathematics", SubjectCategory.MATHEMATICS, AL, AL, 3, 0, null),
            new SubjectDefinition("AMA", "Advanced Mathematics", SubjectCategory.MATHEMATICS, AL, AL, 7, 0, null),
            new SubjectDefinition("ECO", "Economics", SubjectCategory.BUSINESS, AL, AL, 6, 0, null));

    private static Map<String, CombinationSubjectType> combo(String a, String b, String c, boolean withBam) {
        java.util.LinkedHashMap<String, CombinationSubjectType> map = new java.util.LinkedHashMap<>();
        map.put(a, CombinationSubjectType.PRINCIPAL);
        map.put(b, CombinationSubjectType.PRINCIPAL);
        map.put(c, CombinationSubjectType.PRINCIPAL);
        map.put("GS", CombinationSubjectType.COMPULSORY);
        if (withBam) {
            map.put("BAM", CombinationSubjectType.SUBSIDIARY);
        }
        return map;
    }

    public static final List<CombinationDefinition> COMBINATIONS = List.of(
            new CombinationDefinition("PCM", "Physics, Chemistry, Advanced Mathematics", combo("PHY", "CHE", "AMA", false)),
            new CombinationDefinition("PCB", "Physics, Chemistry, Biology", combo("PHY", "CHE", "BIO", true)),
            new CombinationDefinition("PGM", "Physics, Geography, Advanced Mathematics", combo("PHY", "GEO", "AMA", false)),
            new CombinationDefinition("CBG", "Chemistry, Biology, Geography", combo("CHE", "BIO", "GEO", true)),
            new CombinationDefinition("EGM", "Economics, Geography, Advanced Mathematics", combo("ECO", "GEO", "AMA", false)),
            new CombinationDefinition("HGE", "History, Geography, Economics", combo("HIS", "GEO", "ECO", true)),
            new CombinationDefinition("HGL", "History, Geography, English Language", combo("HIS", "GEO", "ENG", true)),
            new CombinationDefinition("HGK", "History, Geography, Kiswahili", combo("HIS", "GEO", "KIS", true)),
            new CombinationDefinition("HKL", "History, Kiswahili, English Language", combo("HIS", "KIS", "ENG", true)));

    private TanzanianCurriculum() {
    }

    public static Optional<SubjectDefinition> subject(String code) {
        return SUBJECTS.stream().filter(s -> s.code().equals(code)).findFirst();
    }

    /** Subjects of a level with whether they are compulsory there. */
    public static Map<SubjectDefinition, Boolean> subjectsOfLevel(String levelCode) {
        Map<SubjectDefinition, Boolean> result = new java.util.LinkedHashMap<>();
        SUBJECTS.stream().filter(s -> s.levels().contains(levelCode))
                .forEach(s -> result.put(s, !s.electiveIn().contains(levelCode)));
        return result;
    }

    /** Default weekly load of a subject in a level; A-Level principal subjects get more periods. */
    public static int periodsPerWeek(String subjectCode, String levelCode) {
        int base = subject(subjectCode).map(SubjectDefinition::periodsPerWeek).orElse(4);
        if ("A_LEVEL".equals(levelCode) && !"GS".equals(subjectCode) && !"BAM".equals(subjectCode) && base < 6) {
            return 6;
        }
        return base;
    }
}
