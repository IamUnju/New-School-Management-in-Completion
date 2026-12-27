package com.schoolmanagement.examinations.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Competition ranking ("1, 2, 2, 4"): a higher score is better, equal scores (to two decimals) share a position and the
 * next position skips. Entries without a score get no position.
 */
public final class Positions {

    private Positions() {
    }

    public static <K> Map<K, Integer> rank(Map<K, BigDecimal> scores) {
        List<Map.Entry<K, BigDecimal>> ordered = scores.entrySet().stream().filter(e -> e.getValue() != null)
                .sorted(Map.Entry.<K, BigDecimal>comparingByValue(Comparator.comparing(Positions::rounded)).reversed())
                .toList();
        Map<K, Integer> positions = new HashMap<>();
        BigDecimal previous = null;
        int position = 0;
        for (int i = 0; i < ordered.size(); i++) {
            BigDecimal value = rounded(ordered.get(i).getValue());
            if (previous == null || value.compareTo(previous) != 0) {
                position = i + 1;
                previous = value;
            }
            positions.put(ordered.get(i).getKey(), position);
        }
        return positions;
    }

    private static BigDecimal rounded(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
