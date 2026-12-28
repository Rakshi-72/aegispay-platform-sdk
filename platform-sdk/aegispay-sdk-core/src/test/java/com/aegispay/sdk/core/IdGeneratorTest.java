package com.aegispay.sdk.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class IdGeneratorTest {

    @Test
    void generatesRfc9562Version7TimeOrderedIds() {
        UUID earlier = IdGenerator.newUuidV7(1_700_000_000_000L);
        UUID later = IdGenerator.newUuidV7(1_700_000_001_000L);

        assertEquals(7, earlier.version());
        assertEquals(2, earlier.variant());
        assertEquals(7, later.version());
        assertEquals(2, later.variant());
        assertTrue(earlier.toString().compareTo(later.toString()) < 0);
    }
}
