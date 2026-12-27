package com.schoolmanagement.shared.domain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UuidV7Test {

    @Test
    void generatesVersion7WithIetfVariant() {
        UUID uuid = UuidV7.generate();
        assertThat(uuid.version()).isEqualTo(7);
        assertThat(uuid.variant()).isEqualTo(2);
    }

    @Test
    void embedsCurrentTimestamp() {
        long before = System.currentTimeMillis();
        UUID uuid = UuidV7.generate();
        long after = System.currentTimeMillis();
        assertThat(UuidV7.timestampOf(uuid)).isBetween(before, after + 1);
    }

    @Test
    void isUniqueAndMonotonicWithinOneJvm() {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 50_000; i++) {
            ids.add(UuidV7.generate());
        }
        Set<UUID> unique = new HashSet<>(ids);
        assertThat(unique).hasSize(ids.size());
        for (int i = 1; i < ids.size(); i++) {
            // UUID.compareTo is signed; compare the unsigned most significant bits instead
            assertThat(Long.compareUnsigned(ids.get(i - 1).getMostSignificantBits(), ids.get(i).getMostSignificantBits()))
                    .isLessThan(0);
        }
    }
}
