package com.aegispay.sdk.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aegispay.sdk.apicompat.ProblemException;
import com.aegispay.sdk.core.TenantId;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecuritySdkTest {

    @Test
    void apiKeysGenerateHashAndVerifyInConstantTime() {
        ApiKeyService svc = new ApiKeyService("super-secret-pepper-for-tests-123".getBytes(StandardCharsets.UTF_8));
        ApiKeyService other = new ApiKeyService("different-pepper-value-for-tests!".getBytes(StandardCharsets.UTF_8));

        var key = svc.generate(true);
        assertTrue(key.rawKey().startsWith("ap_live_" + key.prefix() + "_"));
        assertEquals(key.prefix(), svc.extractPrefix(key.rawKey()).orElseThrow());
        assertTrue(svc.verify(key.rawKey(), key.keyHash()));
        assertFalse(svc.verify(key.rawKey() + "x", key.keyHash()));
        assertFalse(other.verify(key.rawKey(), key.keyHash()));
        assertFalse(svc.verify("not-a-key", key.keyHash()));
        assertThrows(IllegalArgumentException.class, () -> new ApiKeyService("short".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void dualSecretWebhookSignatureSupportsRotationAndRejectsReplaysOrTampering() {
        String body = "{\"eventId\":\"evt-1\",\"amount\":\"50.00\"}";
        Instant signedAt = Instant.parse("2026-12-25T10:00:00Z");
        String header = WebhookSignature.signHeader(body, signedAt, "new-secret", "old-secret");

        assertTrue(WebhookSignature.verify(
                header, body, signedAt.plusSeconds(120), Duration.ofMinutes(5), List.of("new-secret")));
        assertTrue(WebhookSignature.verify(
                header, body, signedAt.plusSeconds(120), Duration.ofMinutes(5), List.of("old-secret")));
        assertFalse(WebhookSignature.verify(
                header, body, signedAt.plusSeconds(120), Duration.ofMinutes(5), List.of("wrong-secret")));
        // Replay outside 5-minute window
        assertFalse(WebhookSignature.verify(
                header, body, signedAt.plusSeconds(301), Duration.ofMinutes(5), List.of("new-secret")));
        // Tampered payload
        assertFalse(WebhookSignature.verify(
                header, body.replace("50.00", "99.00"), signedAt.plusSeconds(30), Duration.ofMinutes(5), List.of("new-secret")));
    }

    @Test
    void tenantClaimExtractorFailsClosedAndResourceGuardPreventsBolaEnumeration() {
        assertEquals(new TenantId("merchant-a"), TenantClaimExtractor.extract(Map.of("tid", "merchant-a")));
        assertThrows(SecurityException.class, () -> TenantClaimExtractor.extract(Map.of()));
        assertThrows(SecurityException.class, () -> TenantClaimExtractor.extract(Map.of("tid", "INVALID TENANT!")));
        assertThrows(SecurityException.class, () -> TenantClaimExtractor.extract(Map.of("tid", 12345)));

        // Missing permission -> 403
        ProblemException forbidden = assertThrows(ProblemException.class, () ->
                ResourceAccessGuard.requirePermission(Set.of("payment:read"), "payment:write", "corr-1"));
        assertEquals(403, forbidden.problem().status());

        // Cross-tenant ownership mismatch -> 404 (not 403!) to block IDOR/BOLA enumeration
        ProblemException notFound = assertThrows(ProblemException.class, () ->
                ResourceAccessGuard.requireTenantOwnership(
                        new TenantId("merchant-b"), new TenantId("merchant-a"), "Payment", "pay-1", "corr-2"));
        assertEquals(404, notFound.problem().status());
        ResourceAccessGuard.requireTenantOwnership(
                new TenantId("merchant-a"), new TenantId("merchant-a"), "Payment", "pay-1", "corr-3");
    }

    @Test
    void ssrfGuardBlocksInternalMetadataAndAllowsPublicHttps() {
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("http://93.184.216.34/hook", false, host -> new InetAddress[]{InetAddress.getByName("93.184.216.34")}));
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("https://localhost/hook", false, host -> new InetAddress[]{InetAddress.getByName("127.0.0.1")}));
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("https://hook.evil/cb", false, host -> new InetAddress[]{InetAddress.getByName("169.254.169.254")}));
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("https://hook.evil/cb", false, host -> new InetAddress[]{InetAddress.getByName("10.0.0.5")}));
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("https://hook.evil/cb", false, host -> new InetAddress[]{InetAddress.getByName("192.168.1.20")}));
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("https://hook.evil/cb", false, host -> new InetAddress[]{InetAddress.getByName("::1")}));
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("https://hook.evil/cb", false, host -> new InetAddress[]{InetAddress.getByName("100.64.0.10")}));
        assertThrows(SecurityException.class, () ->
                SsrfGuard.validateOutboundUrl("https://hook.evil/cb", false, host -> new InetAddress[]{InetAddress.getByName("::ffff:127.0.0.1")}));

        var ok = SsrfGuard.validateOutboundUrl(
                "https://webhooks.merchant.example/payment",
                false,
                host -> new InetAddress[]{InetAddress.getByName("93.184.216.34")});
        assertEquals("https", ok.getScheme());
    }

    @Test
    void checksCertificateExpiryStatus(@TempDir Path dir) throws Exception {
        Path keytool = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name", "").toLowerCase().contains("win") ? "keytool.exe" : "keytool");
        Path ks = dir.resolve("test.p12");
        Process p = new ProcessBuilder(
                keytool.toString(), "-genkeypair", "-alias", "svc", "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=aegispay-test", "-keystore", ks.toString(), "-storetype", "PKCS12",
                "-storepass", "changeit", "-keypass", "changeit", "-validity", "10")
                .redirectErrorStream(true)
                .start();
        assertEquals(0, p.waitFor(), new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8));

        Clock nowClock = Clock.systemUTC();
        var ok = TlsCertExpiryCheck.checkKeyStore(ks, "changeit".toCharArray(), "svc", nowClock, Duration.ofDays(3));
        assertEquals(TlsCertExpiryCheck.Status.OK, ok.status());

        Clock soonClock = Clock.fixed(ok.notAfter().minus(Duration.ofDays(2)), ZoneOffset.UTC);
        var soon = TlsCertExpiryCheck.checkKeyStore(ks, "changeit".toCharArray(), "svc", soonClock, Duration.ofDays(3));
        assertEquals(TlsCertExpiryCheck.Status.EXPIRING_SOON, soon.status());

        Clock expiredClock = Clock.fixed(ok.notAfter().plus(Duration.ofSeconds(1)), ZoneOffset.UTC);
        var expired = TlsCertExpiryCheck.checkKeyStore(ks, "changeit".toCharArray(), "svc", expiredClock, Duration.ofDays(3));
        assertEquals(TlsCertExpiryCheck.Status.EXPIRED, expired.status());
    }
}
