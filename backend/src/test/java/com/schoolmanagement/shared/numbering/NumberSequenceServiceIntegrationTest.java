package com.schoolmanagement.shared.numbering;

import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestSchools;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class NumberSequenceServiceIntegrationTest {

    @Autowired
    NumberSequenceService sequences;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transactions;

    @Test
    void countsPerSchoolTypeAndScope() {
        UUID schoolA = TestSchools.create(jdbc, "Alpha");
        UUID schoolB = TestSchools.create(jdbc, "Beta");

        assertThat(sequences.next(schoolA, SequenceType.ADMISSION, "2027")).isEqualTo(1);
        assertThat(sequences.next(schoolA, SequenceType.ADMISSION, "2027")).isEqualTo(2);
        assertThat(sequences.next(schoolA, SequenceType.ADMISSION, "2028")).isEqualTo(1);
        assertThat(sequences.next(schoolA, SequenceType.INVOICE)).isEqualTo(1);
        assertThat(sequences.next(schoolB, SequenceType.ADMISSION, "2027")).isEqualTo(1);
        assertThat(sequences.nextFormatted(schoolA, SequenceType.RECEIPT, "", "RCT-", 6)).isEqualTo("RCT-000001");
    }

    @Test
    void rolledBackIncrementIsNotConsumed() {
        UUID school = TestSchools.create(jdbc, "Gamma");
        sequences.next(school, SequenceType.RECEIPT);
        try {
            transactions.executeWithoutResult(status -> {
                sequences.next(school, SequenceType.RECEIPT);
                status.setRollbackOnly();
            });
        } finally {
            assertThat(sequences.next(school, SequenceType.RECEIPT)).isEqualTo(2);
        }
    }

    @Test
    void neverIssuesDuplicatesUnderConcurrency() throws Exception {
        UUID school = TestSchools.create(jdbc, "Concurrent");
        int threads = 16;
        int perThread = 25;
        Set<Long> issued = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        issued.add(transactions.execute(status -> sequences.next(school, SequenceType.EXAMINATION, "exam-1")));
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(issued).hasSize(threads * perThread)
                .containsExactlyInAnyOrderElementsOf(LongStream.rangeClosed(1, threads * perThread).boxed().toList());
    }
}
