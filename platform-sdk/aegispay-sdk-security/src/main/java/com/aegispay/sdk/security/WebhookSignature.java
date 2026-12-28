package com.aegispay.sdk.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Dual-secret HMAC-SHA256 webhook signing and replay-protected verification
 * ({@code t=<epochSec>,v1=<hex_active>[,v1=<hex_previous>]}).
 */
public final class WebhookSignature {
    public static final String HEADER_NAME = "X-AegisPay-Signature";
    private static final String HMAC_ALGO = "HmacSHA256";

    private WebhookSignature() {}

    public static String signHeader(String payload, Instant timestamp, String activeSecret, String previousSecret) {
        Objects.requireNonNull(payload, "payload must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        requireNonBlank(activeSecret, "activeSecret");

        long epochSec = timestamp.getEpochSecond();
        StringBuilder header = new StringBuilder("t=").append(epochSec)
                .append(",v1=").append(computeHex(epochSec, payload, activeSecret));
        if (previousSecret != null && !previousSecret.isBlank()) {
            header.append(",v1=").append(computeHex(epochSec, payload, previousSecret));
        }
        return header.toString();
    }

    public static boolean verify(
            String signatureHeader,
            String payload,
            Instant now,
            Duration maxSkew,
            List<String> validSecrets) {
        if (signatureHeader == null || signatureHeader.isBlank() || payload == null
                || now == null || maxSkew == null || validSecrets == null || validSecrets.isEmpty()) {
            return false;
        }
        Long epochSec = null;
        List<String> signatureCandidates = new ArrayList<>();
        for (String headerPart : signatureHeader.split(",")) {
            String trimmedPart = headerPart.trim();
            if (trimmedPart.startsWith("t=")) {
                try {
                    epochSec = Long.parseLong(trimmedPart.substring(2));
                } catch (NumberFormatException parseException) {
                    return false;
                }
            } else if (trimmedPart.startsWith("v1=")) {
                signatureCandidates.add(trimmedPart.substring(3));
            }
        }
        if (epochSec == null || signatureCandidates.isEmpty()) {
            return false;
        }
        long ageSeconds = Math.abs(now.getEpochSecond() - epochSec);
        if (ageSeconds > maxSkew.toSeconds()) {
            return false;
        }
        boolean hasMatchingSignature = false;
        for (String secret : validSecrets) {
            if (secret == null || secret.isBlank()) {
                continue;
            }
            byte[] expectedSignatureBytes = computeHex(epochSec, payload, secret).getBytes(StandardCharsets.US_ASCII);
            for (String candidate : signatureCandidates) {
                byte[] providedSignatureBytes = candidate.getBytes(StandardCharsets.US_ASCII);
                if (MessageDigest.isEqual(expectedSignatureBytes, providedSignatureBytes)) {
                    hasMatchingSignature = true;
                }
            }
        }
        return hasMatchingSignature;
    }

    private static String computeHex(long epochSec, String payload, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGO));
            byte[] digest = mac.doFinal((epochSec + "." + payload).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException cryptoException) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", cryptoException);
        }
    }

    private static void requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be null or blank");
        }
    }
}
