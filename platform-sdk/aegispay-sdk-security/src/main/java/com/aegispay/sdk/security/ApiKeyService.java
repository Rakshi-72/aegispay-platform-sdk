package com.aegispay.sdk.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Issues and verifies merchant API keys ({@code ap_live_<prefix>_<secret>}).
 * Stores only keyed HMAC-SHA256 digests + lookup prefix; compares in constant time.
 */
public final class ApiKeyService {
    private static final String HMAC_ALGO = "HmacSHA256";
    private static final Pattern KEY_FORMAT = Pattern.compile("^ap_(live|test)_([0-9a-f]{8})_([A-Za-z0-9_-]{43})$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] serverPepper;

    public record GeneratedApiKey(String rawKey, String prefix, String keyHash) {}

    public ApiKeyService(byte[] serverPepper) {
        Objects.requireNonNull(serverPepper, "serverPepper must not be null");
        if (serverPepper.length < 16) {
            throw new IllegalArgumentException("serverPepper must be at least 16 bytes");
        }
        this.serverPepper = serverPepper.clone();
    }

    public GeneratedApiKey generate(boolean liveMode) {
        byte[] prefixBytes = new byte[4];
        byte[] secretBytes = new byte[32];
        RANDOM.nextBytes(prefixBytes);
        RANDOM.nextBytes(secretBytes);
        String prefix = HexFormat.of().formatHex(prefixBytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(secretBytes);
        String rawKey = "ap_" + (liveMode ? "live" : "test") + "_" + prefix + "_" + secret;
        return new GeneratedApiKey(rawKey, prefix, hash(rawKey));
    }

    public Optional<String> extractPrefix(String rawKey) {
        if (rawKey == null) {
            return Optional.empty();
        }
        Matcher matcher = KEY_FORMAT.matcher(rawKey);
        return matcher.matches() ? Optional.of(matcher.group(2)) : Optional.empty();
    }

    public String hash(String rawKey) {
        if (extractPrefix(rawKey).isEmpty()) {
            throw new IllegalArgumentException("Malformed AegisPay API key");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(serverPepper, HMAC_ALGO));
            return HexFormat.of().formatHex(mac.doFinal(rawKey.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException cryptoException) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", cryptoException);
        }
    }

    public boolean verify(String rawKey, String expectedHexHash) {
        if (rawKey == null || expectedHexHash == null || extractPrefix(rawKey).isEmpty()) {
            return false;
        }
        byte[] actualHashBytes = hash(rawKey).getBytes(StandardCharsets.US_ASCII);
        byte[] expectedHashBytes = expectedHexHash.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(actualHashBytes, expectedHashBytes);
    }
}
