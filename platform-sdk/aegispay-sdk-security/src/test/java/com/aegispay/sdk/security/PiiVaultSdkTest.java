package com.aegispay.sdk.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aegispay.sdk.core.TenantId;
import com.aegispay.sdk.security.EnvelopeEncryptor.EncryptedPayload;
import com.aegispay.sdk.security.KeyWrapper.WrappedKey;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class PiiVaultSdkTest {

    private static final class InMemoryAesKeyWrapper implements KeyWrapper {
        private static final int IV_BYTES = 12;
        private static final SecureRandom RANDOM = new SecureRandom();
        private final String activeKeyId;
        private final Map<String, byte[]> keysById = new ConcurrentHashMap<>();

        InMemoryAesKeyWrapper(String activeKeyId, byte[] keyBytes) {
            this.activeKeyId = activeKeyId;
            this.keysById.put(activeKeyId, keyBytes.clone());
        }

        void shredKey(String keyId) {
            keysById.remove(keyId);
        }

        @Override
        public WrappedKey wrap(byte[] rawDataKey) {
            byte[] kekBytes = keysById.get(activeKeyId);
            byte[] initializationVector = new byte[IV_BYTES];
            RANDOM.nextBytes(initializationVector);
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(kekBytes, "AES"), new GCMParameterSpec(128, initializationVector));
                byte[] encryptedKey = cipher.doFinal(rawDataKey);
                byte[] combined = new byte[IV_BYTES + encryptedKey.length];
                System.arraycopy(initializationVector, 0, combined, 0, IV_BYTES);
                System.arraycopy(encryptedKey, 0, combined, IV_BYTES, encryptedKey.length);
                return new WrappedKey(activeKeyId, combined);
            } catch (GeneralSecurityException cryptoException) {
                throw new IllegalStateException(cryptoException);
            }
        }

        @Override
        public byte[] unwrap(WrappedKey wrappedKey) {
            byte[] kekBytes = keysById.get(wrappedKey.keyId());
            if (kekBytes == null) {
                throw new SecurityException("KEK not found or crypto-shredded: " + wrappedKey.keyId());
            }
            byte[] combined = wrappedKey.ciphertext();
            byte[] initializationVector = new byte[IV_BYTES];
            byte[] encryptedKey = new byte[combined.length - IV_BYTES];
            System.arraycopy(combined, 0, initializationVector, 0, IV_BYTES);
            System.arraycopy(combined, IV_BYTES, encryptedKey, 0, encryptedKey.length);
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(kekBytes, "AES"), new GCMParameterSpec(128, initializationVector));
                return cipher.doFinal(encryptedKey);
            } catch (GeneralSecurityException cryptoException) {
                throw new SecurityException("Failed to unwrap DEK", cryptoException);
            }
        }
    }

    @Test
    void piiTokenAcceptsOpaqueTokensAndRejectsRawCustomerData() {
        PiiToken generatedToken = PiiToken.generate();
        assertTrue(generatedToken.value().startsWith("pii_tok_"));
        assertEquals(generatedToken.value(), generatedToken.toString());

        assertThrows(IllegalArgumentException.class, () -> new PiiToken("alice@example.com"));
        assertThrows(IllegalArgumentException.class, () -> new PiiToken("4111111111111111"));
        assertThrows(IllegalArgumentException.class, () -> new PiiToken("pii_tok_short"));
        assertThrows(IllegalArgumentException.class, () -> new PiiToken("pii_tok_bad value with spaces"));
    }

    @Test
    void blindIndexNormalizesAndIsolatesTenantsAndFields() {
        byte[] pepper = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        BlindIndexService blindIndexService = new BlindIndexService(pepper);
        TenantId tenantA = new TenantId("merchant-a");
        TenantId tenantB = new TenantId("merchant-b");

        String digestA1 = blindIndexService.compute(tenantA, "email", "Alice@Example.com");
        String digestA2 = blindIndexService.compute(tenantA, "email", "  alice@example.com ");
        String digestB = blindIndexService.compute(tenantB, "email", "alice@example.com");
        String phoneDigest = blindIndexService.compute(tenantA, "phone", "alice@example.com");

        assertEquals(digestA1, digestA2);
        assertNotEquals(digestA1, digestB);
        assertNotEquals(digestA1, phoneDigest);
        assertTrue(blindIndexService.verify(tenantA, "email", "alice@example.com", digestA1));
        assertFalse(blindIndexService.verify(tenantB, "email", "alice@example.com", digestA1));
        assertThrows(IllegalArgumentException.class,
                () -> new BlindIndexService("too-short".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void envelopeEncryptorEnforcesAadSupportsKeyRotationAndCryptoShredding() {
        byte[] kekV1 = "11111111111111111111111111111111".getBytes(StandardCharsets.UTF_8);
        byte[] kekV2 = "22222222222222222222222222222222".getBytes(StandardCharsets.UTF_8);
        InMemoryAesKeyWrapper wrapperV1 = new InMemoryAesKeyWrapper("kek-v1", kekV1);
        InMemoryAesKeyWrapper wrapperV2 = new InMemoryAesKeyWrapper("kek-v2", kekV2);

        TenantId tenantA = new TenantId("merchant-a");
        TenantId tenantB = new TenantId("merchant-b");
        PiiToken token = PiiToken.generate();

        EncryptedPayload encryptedPayload = EnvelopeEncryptor.encrypt(
                wrapperV1, tenantA, token, "email", "alice@example.com");
        assertEquals("kek-v1", encryptedPayload.keyId());
        assertEquals("alice@example.com",
                EnvelopeEncryptor.decrypt(wrapperV1, tenantA, token, "email", encryptedPayload));

        // Wrong tenant, token, or field AAD must fail authentication.
        assertThrows(SecurityException.class, () ->
                EnvelopeEncryptor.decrypt(wrapperV1, tenantB, token, "email", encryptedPayload));
        assertThrows(SecurityException.class, () ->
                EnvelopeEncryptor.decrypt(wrapperV1, tenantA, PiiToken.generate(), "email", encryptedPayload));
        assertThrows(SecurityException.class, () ->
                EnvelopeEncryptor.decrypt(wrapperV1, tenantA, token, "phone", encryptedPayload));

        // Tampered ciphertext must fail authentication.
        byte[] tamperedBytes = encryptedPayload.ciphertext().clone();
        tamperedBytes[0] ^= 0x01;
        EncryptedPayload tamperedPayload = new EncryptedPayload(
                encryptedPayload.keyId(),
                encryptedPayload.wrappedDataKey(),
                encryptedPayload.initializationVector(),
                tamperedBytes,
                encryptedPayload.schemaVersion());
        assertThrows(SecurityException.class, () ->
                EnvelopeEncryptor.decrypt(wrapperV1, tenantA, token, "email", tamperedPayload));

        // Key rotation re-wraps DEK under kek-v2 without re-encrypting ciphertext.
        EncryptedPayload rotatedPayload = EnvelopeEncryptor.reWrapDataKey(wrapperV1, wrapperV2, encryptedPayload);
        assertEquals("kek-v2", rotatedPayload.keyId());
        assertEquals("alice@example.com",
                EnvelopeEncryptor.decrypt(wrapperV2, tenantA, token, "email", rotatedPayload));

        // Crypto-shredding kek-v2 renders ciphertext permanently unreadable.
        wrapperV2.shredKey("kek-v2");
        assertThrows(SecurityException.class, () ->
                EnvelopeEncryptor.decrypt(wrapperV2, tenantA, token, "email", rotatedPayload));
    }
}
