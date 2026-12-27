package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.timetable.domain.model.Period;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The school's day plans: the school-wide plan (periods without a level) and level-specific plans.
 * A class follows its education level's plan when one exists, otherwise the school-wide plan.
 */
public final class DayPlans {

    public static final String SCHOOL_WIDE = "SCHOOL";
    /** Monday to Friday. */
    public static final List<Integer> SCHOOL_DAYS = List.of(1, 2, 3, 4, 5);

    private final Map<String, List<Period>> plans = new HashMap<>();

    public DayPlans(List<Period> periods) {
        for (Period period : periods) {
            plans.computeIfAbsent(key(period.getLevelId()), k -> new java.util.ArrayList<>()).add(period);
        }
        plans.values().forEach(list -> list.sort(Comparator.comparingInt(Period::getSequenceNumber)));
    }

    public static String key(UUID levelId) {
        return levelId == null ? SCHOOL_WIDE : levelId.toString();
    }

    public boolean isEmpty() {
        return plans.isEmpty();
    }

    /** The plan key a level uses, or empty when neither the level nor the school has periods. */
    public Optional<String> planFor(UUID levelId) {
        if (levelId != null && plans.containsKey(levelId.toString())) {
            return Optional.of(levelId.toString());
        }
        return plans.containsKey(SCHOOL_WIDE) ? Optional.of(SCHOOL_WIDE) : Optional.empty();
    }

    public List<Period> periods(String plan) {
        return plans.getOrDefault(plan, List.of());
    }

    /** The teaching period right after this one when there is no break in between (for double lessons). */
    public Optional<Period> next(Period period) {
        List<Period> plan = periods(key(period.getLevelId()));
        int index = plan.indexOf(period);
        if (index < 0 || index + 1 >= plan.size()) {
            return Optional.empty();
        }
        Period following = plan.get(index + 1);
        return following.isBreakPeriod() ? Optional.empty() : Optional.of(following);
    }
}
