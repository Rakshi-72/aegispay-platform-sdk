package com.aegispay.sdk.security;

import com.aegispay.sdk.core.TenantId;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Computes tenant- and field-scoped HMAC-SHA256 blind indexes for exact-match lookup
 * and velocity tracking without exposing plaintext PII to indexes, Redis, or Kafka.
 */
public final class BlindIndexService {
    private static final String HMAC_ALGO = "HmacSHA256";
    private static final int MIN_PEPPER_BYTES = 32;

    private final byte[] indexPepper;

    public BlindIndexService(byte[] indexPepper) {
        Objects.requireNonNull(indexPepper, "indexPepper must not be null");
        if (indexPepper.length < MIN_PEPPER_BYTES) {
            throw new IllegalArgumentException("indexPepper must be at least 32 bytes");
        }
        this.indexPepper = indexPepper.clone();
    }

    public String compute(TenantId tenantId, String fieldName, String plaintextValue) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        if (fieldName == null || fieldName.isBlank()) {
            throw new IllegalArgumentException("fieldName must not be blank");
        }
        if (plaintextValue == null || plaintextValue.isBlank()) {
            throw new IllegalArgumentException("plaintextValue must not be blank");
        }
        String normalizedField = fieldName.trim().toLowerCase(Locale.ROOT);
        String normalizedValue = plaintextValue.trim().toLowerCase(Locale.ROOT);
        // Null-byte delimiters prevent boundary collisions across tenant, field, and value.
        String scopedInput = tenantId.value() + '\0' + normalizedField + '\0' + normalizedValue;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(indexPepper, HMAC_ALGO));
            return HexFormat.of().formatHex(mac.doFinal(scopedInput.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException cryptoException) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", cryptoException);
        }
    }

    public boolean verify(TenantId tenantId, String fieldName, String plaintextValue, String expectedHexDigest) {
        if (expectedHexDigest == null || expectedHexDigest.isBlank()) {
            return false;
        }
        byte[] actualDigestBytes = compute(tenantId, fieldName, plaintextValue).getBytes(StandardCharsets.US_ASCII);
        byte[] expectedDigestBytes = expectedHexDigest.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(actualDigestBytes, expectedDigestBytes);
    }
}
