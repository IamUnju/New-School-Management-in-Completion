package com.schoolmanagement.shared.domain;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

/**
 * RFC 9562 UUID version 7 generator: 48-bit Unix epoch milliseconds followed by random bits.
 * IDs are time-ordered, which keeps B-tree indexes compact. Within the same millisecond a
 * 12-bit counter (rand_a) guarantees monotonic ordering from this JVM.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ReentrantLock LOCK = new ReentrantLock();
    private static final Clock CLOCK = Clock.systemUTC();

    private static long lastTimestamp = -1L;
    private static int counter = 0;

    private UuidV7() {
    }

    public static UUID generate() {
        long timestamp;
        int sequence;
        LOCK.lock();
        try {
            timestamp = CLOCK.millis();
            if (timestamp <= lastTimestamp) {
                timestamp = lastTimestamp;
                counter++;
                if (counter > 0xFFF) {
                    // counter exhausted in this millisecond: move to the next logical millisecond
                    timestamp++;
                    counter = 0;
                }
            } else {
                counter = RANDOM.nextInt(0x400); // random start, leaves headroom for increments
            }
            lastTimestamp = timestamp;
            sequence = counter;
        } finally {
            LOCK.unlock();
        }

        long mostSignificant = (timestamp & 0xFFFF_FFFF_FFFFL) << 16
                | 0x7000L                     // version 7
                | (sequence & 0xFFFL);
        long leastSignificant = (RANDOM.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL)
                | 0x8000_0000_0000_0000L;     // IETF variant (10xx)
        return new UUID(mostSignificant, leastSignificant);
    }

    /** Extracts the Unix epoch milliseconds embedded in a version 7 UUID. */
    public static long timestampOf(UUID uuid) {
        if (uuid.version() != 7) {
            throw new IllegalArgumentException("Not a UUIDv7: " + uuid);
        }
        return uuid.getMostSignificantBits() >>> 16;
    }
}
