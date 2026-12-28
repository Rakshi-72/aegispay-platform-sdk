package com.aegispay.sdk.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ResultTest {

    @Test
    void mapsAndFoldsOkAndErr() {
        Result<Integer, String> ok = Result.ok(21);
        Result<Integer, String> doubled = ok.map(v -> v * 2);

        assertTrue(doubled.isOk());
        assertEquals("42", doubled.fold(Object::toString, e -> "ERR:" + e));

        Result<Integer, String> err = Result.err("insufficient_funds");
        assertFalse(err.isOk());
        assertEquals("ERR:insufficient_funds", err.map(v -> v * 2).fold(Object::toString, e -> "ERR:" + e));
    }

    @Test
    void validatesTenantIdAndProblemDetail() {
        assertEquals("merchant-01", new TenantId("merchant-01").value());
        assertThrows(IllegalArgumentException.class, () -> new TenantId("INVALID UPPERCASE"));
        assertThrows(IllegalArgumentException.class, () -> new TenantId("a"));

        ProblemDetail pd = ProblemDetail.of(422, "Unprocessable", "Bad amount", "INVALID_AMOUNT", "corr-1");
        assertEquals(ProblemDetail.DEFAULT_TYPE, pd.type());
        assertThrows(IllegalArgumentException.class, () -> ProblemDetail.of(99, "Bad", "x", "E", "c"));
    }
}
