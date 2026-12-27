package com.schoolmanagement.examinations.domain;

import com.schoolmanagement.examinations.domain.service.Positions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PositionsTest {

    @Test
    void tiesShareAPositionAndTheNextPositionSkips() {
        Map<String, BigDecimal> scores = new HashMap<>();
        scores.put("asha", new BigDecimal("81.50"));
        scores.put("baraka", new BigDecimal("75.00"));
        scores.put("chausiku", new BigDecimal("75.004")); // equal to two decimals
        scores.put("daudi", new BigDecimal("60"));
        scores.put("eliya", null);
        Map<String, Integer> positions = Positions.rank(scores);
        assertThat(positions).containsEntry("asha", 1).containsEntry("baraka", 2).containsEntry("chausiku", 2)
                .containsEntry("daudi", 4).doesNotContainKey("eliya");
    }

    @Test
    void everyoneEqualIsFirst() {
        Map<Integer, BigDecimal> scores = Map.of(1, BigDecimal.TEN, 2, BigDecimal.TEN, 3, BigDecimal.TEN);
        assertThat(Positions.rank(scores).values()).containsOnly(1);
        assertThat(Positions.rank(Map.<Integer, BigDecimal>of())).isEmpty();
    }
}
