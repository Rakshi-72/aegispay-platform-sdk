package com.aegispay.sdk.testing;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Ephemeral RS256 JWT minting helper matching Keycloak 26's {@code realm_access.roles},
 * {@code tid}, {@code iss}, and {@code aud} claims — zero hardcoded private keys in Git.
 */
public final class TestJwtIssuer {
    public static final String DEFAULT_ISSUER = "http://localhost:8180/realms/aegispay";
    public static final String DEFAULT_AUDIENCE = "aegispay-api";

    private static final String KEY_ID = "test-key-1";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private final KeyPair keyPair;

    public TestJwtIssuer() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            this.keyPair = generator.generateKeyPair();
        } catch (GeneralSecurityException cryptoException) {
            throw new IllegalStateException("Failed to generate ephemeral RSA keypair", cryptoException);
        }
    }

    public String publicKeyBase64() {
        return Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
    }

    public String jwksJson() {
        RSAPublicKey rsaPublicKey = (RSAPublicKey) keyPair.getPublic();
        String modulus = encodeUnsigned(rsaPublicKey.getModulus());
        String exponent = encodeUnsigned(rsaPublicKey.getPublicExponent());
        return "{\"keys\":[{\"kty\":\"RSA\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"" + KEY_ID
                + "\",\"n\":\"" + modulus + "\",\"e\":\"" + exponent + "\"}]}";
    }

    public String mint(String subject, String tenantId, List<String> roles) {
        return mint(subject, tenantId, roles, DEFAULT_ISSUER, DEFAULT_AUDIENCE, Duration.ofMinutes(5));
    }

    public String mint(
            String subject,
            String tenantId,
            List<String> roles,
            String issuer,
            String audience,
            Duration lifetime) {
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(issuer, "issuer must not be null");
        Objects.requireNonNull(audience, "audience must not be null");
        Objects.requireNonNull(lifetime, "lifetime must not be null");

        long issuedAt = Instant.now().getEpochSecond();
        long expiresAt = issuedAt + lifetime.toSeconds();
        String headerJson = "{\"alg\":\"RS256\",\"typ\":\"JWT\",\"kid\":\"" + KEY_ID + "\"}";
        String rolesJson = roles == null
                ? ""
                : roles.stream()
                        .map(role -> "\"" + escapeJson(role) + "\"")
                        .collect(Collectors.joining(","));
        String tenantClaim = tenantId == null
                ? ""
                : "\"tid\":\"" + escapeJson(tenantId) + "\",";
        String payloadJson = "{"
                + "\"iss\":\"" + escapeJson(issuer) + "\","
                + "\"aud\":\"" + escapeJson(audience) + "\","
                + "\"sub\":\"" + escapeJson(subject) + "\","
                + tenantClaim
                + "\"realm_access\":{\"roles\":[" + rolesJson + "]},"
                + "\"iat\":" + issuedAt + ","
                + "\"exp\":" + expiresAt
                + "}";

        String signingInput = URL_ENCODER.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8))
                + "." + URL_ENCODER.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(keyPair.getPrivate());
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            String signaturePart = URL_ENCODER.encodeToString(signature.sign());
            return signingInput + "." + signaturePart;
        } catch (GeneralSecurityException cryptoException) {
            throw new IllegalStateException("Failed to sign test JWT", cryptoException);
        }
    }

    private static String encodeUnsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return URL_ENCODER.encodeToString(bytes);
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
