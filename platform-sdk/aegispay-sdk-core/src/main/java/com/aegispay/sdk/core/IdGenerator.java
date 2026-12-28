package com.aegispay.sdk.core;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Dependency-free RFC 9562 UUIDv7 generator.
 * Time-ordered prefix improves B-tree / WiredTiger index locality in MongoDB.
 */
public final class IdGenerator {
    private static final SecureRandom RANDOM = new SecureRandom();

    private IdGenerator() {}

    public static UUID newUuidV7() {
        return newUuidV7(Instant.now().toEpochMilli());
    }

    static UUID newUuidV7(long epochMillis) {
        long mostSignificantBits = (epochMillis & 0xFFFF_FFFF_FFFFL) << 16;
        mostSignificantBits |= 0x7000L; // version 7
        mostSignificantBits |= RANDOM.nextInt(1 << 12);

        long leastSignificantBits = RANDOM.nextLong();
        leastSignificantBits = (leastSignificantBits & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L; // RFC 4122/9562 variant
        return new UUID(mostSignificantBits, leastSignificantBits);
    }

    public static String newId() {
        return newUuidV7().toString();
    }
}
