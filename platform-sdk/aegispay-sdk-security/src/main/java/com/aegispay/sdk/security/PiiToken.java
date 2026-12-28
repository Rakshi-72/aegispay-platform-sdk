package com.aegispay.sdk.security;

import com.aegispay.sdk.core.IdGenerator;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Opaque surrogate token referencing customer PII stored exclusively inside the external PII Vault.
 * Rejects raw emails, phone numbers, whitespace, and bare numeric strings (e.g., card PANs).
 */
public record PiiToken(String value) {
    private static final String TOKEN_PREFIX = "pii_tok_";
    private static final Pattern TOKEN_FORMAT = Pattern.compile("^pii_tok_[A-Za-z0-9_-]{16,64}$");

    public PiiToken {
        Objects.requireNonNull(value, "PII token must not be null");
        if (!TOKEN_FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "Invalid PII token format; expected '" + TOKEN_PREFIX + "<16..64 opaque chars>'");
        }
    }

    public static PiiToken generate() {
        return new PiiToken(TOKEN_PREFIX + IdGenerator.newId());
    }

    @Override
    public String toString() {
        return value;
    }
}
