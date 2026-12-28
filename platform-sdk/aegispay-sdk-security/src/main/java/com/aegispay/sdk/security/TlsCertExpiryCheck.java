package com.aegispay.sdk.security;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Checks X.509 certificate expiry (PEM or PKCS12) for readiness probes and rotation alerts.
 */
public final class TlsCertExpiryCheck {

    public enum Status {
        OK, EXPIRING_SOON, EXPIRED
    }

    public record CertStatus(String subject, Instant notAfter, long daysRemaining, Status status) {}

    private TlsCertExpiryCheck() {}

    public static CertStatus checkPem(Path certFile, Clock clock, Duration warnThreshold)
            throws IOException, GeneralSecurityException {
        Objects.requireNonNull(certFile, "certFile must not be null");
        try (InputStream certInputStream = Files.newInputStream(certFile)) {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            X509Certificate cert = (X509Certificate) factory.generateCertificate(certInputStream);
            return evaluate(cert, clock, warnThreshold);
        }
    }

    public static CertStatus checkKeyStore(
            Path keyStoreFile,
            char[] password,
            String alias,
            Clock clock,
            Duration warnThreshold) throws IOException, GeneralSecurityException {
        Objects.requireNonNull(keyStoreFile, "keyStoreFile must not be null");
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (InputStream keyStoreInputStream = Files.newInputStream(keyStoreFile)) {
            keyStore.load(keyStoreInputStream, password);
        }
        Certificate cert = keyStore.getCertificate(alias);
        if (!(cert instanceof X509Certificate x509Certificate)) {
            throw new IllegalArgumentException("Alias does not hold an X.509 certificate: " + alias);
        }
        return evaluate(x509Certificate, clock, warnThreshold);
    }

    static CertStatus evaluate(X509Certificate cert, Clock clock, Duration warnThreshold) {
        Instant now = clock.instant();
        Instant notAfter = cert.getNotAfter().toInstant();
        Duration remaining = Duration.between(now, notAfter);
        long daysRemaining = remaining.toDays();
        Status status;
        if (!now.isBefore(notAfter)) {
            status = Status.EXPIRED;
        } else if (remaining.compareTo(warnThreshold) <= 0) {
            status = Status.EXPIRING_SOON;
        } else {
            status = Status.OK;
        }
        return new CertStatus(cert.getSubjectX500Principal().getName(), notAfter, daysRemaining, status);
    }
}
