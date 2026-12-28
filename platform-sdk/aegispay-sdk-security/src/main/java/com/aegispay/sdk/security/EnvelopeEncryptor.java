package com.aegispay.sdk.security;

import com.aegispay.sdk.core.TenantId;
import com.aegispay.sdk.security.KeyWrapper.WrappedKey;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Objects;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM envelope encryptor binding ciphertext to {@code tenantId:token:fieldName} AAD.
 * Enables KMS KEK rotation via {@link #reWrapDataKey} and GDPR erasure by deleting the wrapped DEK.
 */
public final class EnvelopeEncryptor {
    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_ALGORITHM = "AES";
    private static final int DATA_KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int CURRENT_SCHEMA_VERSION = 1;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public record EncryptedPayload(
            String keyId,
            byte[] wrappedDataKey,
            byte[] initializationVector,
            byte[] ciphertext,
            int schemaVersion) {
        public EncryptedPayload {
            if (keyId == null || keyId.isBlank()) {
                throw new IllegalArgumentException("keyId must not be blank");
            }
            Objects.requireNonNull(wrappedDataKey, "wrappedDataKey must not be null");
            Objects.requireNonNull(initializationVector, "initializationVector must not be null");
            Objects.requireNonNull(ciphertext, "ciphertext must not be null");
            if (initializationVector.length != IV_BYTES) {
                throw new IllegalArgumentException("AES-GCM IV must be 12 bytes");
            }
            if (ciphertext.length == 0) {
                throw new IllegalArgumentException("ciphertext must not be empty");
            }
            wrappedDataKey = wrappedDataKey.clone();
            initializationVector = initializationVector.clone();
            ciphertext = ciphertext.clone();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof EncryptedPayload that)) {
                return false;
            }
            return schemaVersion == that.schemaVersion
                    && Objects.equals(keyId, that.keyId)
                    && Arrays.equals(wrappedDataKey, that.wrappedDataKey)
                    && Arrays.equals(initializationVector, that.initializationVector)
                    && Arrays.equals(ciphertext, that.ciphertext);
        }

        @Override
        public int hashCode() {
            int result = Objects.hash(keyId, schemaVersion);
            result = 31 * result + Arrays.hashCode(wrappedDataKey);
            result = 31 * result + Arrays.hashCode(initializationVector);
            return 31 * result + Arrays.hashCode(ciphertext);
        }

        @Override
        public String toString() {
            return "EncryptedPayload[keyId=" + keyId
                    + ", wrappedDataKeyBytes=" + wrappedDataKey.length
                    + ", ivBytes=" + initializationVector.length
                    + ", ciphertextBytes=" + ciphertext.length
                    + ", schemaVersion=" + schemaVersion + "]";
        }
    }

    private EnvelopeEncryptor() {}

    public static EncryptedPayload encrypt(
            KeyWrapper keyWrapper,
            TenantId tenantId,
            PiiToken token,
            String fieldName,
            String plaintextValue) {
        Objects.requireNonNull(keyWrapper, "keyWrapper must not be null");
        if (plaintextValue == null || plaintextValue.isEmpty()) {
            throw new IllegalArgumentException("plaintextValue must not be empty");
        }
        byte[] associatedData = buildAssociatedData(tenantId, token, fieldName);
        byte[] dataKeyBytes = new byte[DATA_KEY_BYTES];
        byte[] initializationVector = new byte[IV_BYTES];
        SECURE_RANDOM.nextBytes(dataKeyBytes);
        SECURE_RANDOM.nextBytes(initializationVector);
        try {
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(dataKeyBytes, KEY_ALGORITHM),
                    new GCMParameterSpec(TAG_BITS, initializationVector));
            cipher.updateAAD(associatedData);
            byte[] ciphertext = cipher.doFinal(plaintextValue.getBytes(StandardCharsets.UTF_8));
            WrappedKey wrappedKey = keyWrapper.wrap(dataKeyBytes);
            return new EncryptedPayload(
                    wrappedKey.keyId(),
                    wrappedKey.ciphertext(),
                    initializationVector,
                    ciphertext,
                    CURRENT_SCHEMA_VERSION);
        } catch (GeneralSecurityException cryptoException) {
            throw new IllegalStateException("AES-256-GCM envelope encryption failed", cryptoException);
        } finally {
            Arrays.fill(dataKeyBytes, (byte) 0);
        }
    }

    public static String decrypt(
            KeyWrapper keyWrapper,
            TenantId tenantId,
            PiiToken token,
            String fieldName,
            EncryptedPayload encryptedPayload) {
        Objects.requireNonNull(keyWrapper, "keyWrapper must not be null");
        Objects.requireNonNull(encryptedPayload, "encryptedPayload must not be null");
        byte[] associatedData = buildAssociatedData(tenantId, token, fieldName);
        byte[] dataKeyBytes = keyWrapper.unwrap(new WrappedKey(
                encryptedPayload.keyId(), encryptedPayload.wrappedDataKey()));
        try {
            if (dataKeyBytes.length != DATA_KEY_BYTES) {
                throw new SecurityException("Unwrapped DEK must be 32 bytes");
            }
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    new SecretKeySpec(dataKeyBytes, KEY_ALGORITHM),
                    new GCMParameterSpec(TAG_BITS, encryptedPayload.initializationVector()));
            cipher.updateAAD(associatedData);
            byte[] plaintextBytes = cipher.doFinal(encryptedPayload.ciphertext());
            return new String(plaintextBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException cryptoException) {
            throw new SecurityException("Envelope decryption failed (tampered data or invalid key)", cryptoException);
        } finally {
            Arrays.fill(dataKeyBytes, (byte) 0);
        }
    }

    public static EncryptedPayload reWrapDataKey(
            KeyWrapper previousKeyWrapper,
            KeyWrapper nextKeyWrapper,
            EncryptedPayload encryptedPayload) {
        Objects.requireNonNull(previousKeyWrapper, "previousKeyWrapper must not be null");
        Objects.requireNonNull(nextKeyWrapper, "nextKeyWrapper must not be null");
        Objects.requireNonNull(encryptedPayload, "encryptedPayload must not be null");
        byte[] dataKeyBytes = previousKeyWrapper.unwrap(new WrappedKey(
                encryptedPayload.keyId(), encryptedPayload.wrappedDataKey()));
        try {
            WrappedKey reWrappedKey = nextKeyWrapper.wrap(dataKeyBytes);
            return new EncryptedPayload(
                    reWrappedKey.keyId(),
                    reWrappedKey.ciphertext(),
                    encryptedPayload.initializationVector(),
                    encryptedPayload.ciphertext(),
                    encryptedPayload.schemaVersion());
        } finally {
            Arrays.fill(dataKeyBytes, (byte) 0);
        }
    }

    private static byte[] buildAssociatedData(TenantId tenantId, PiiToken token, String fieldName) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(token, "token must not be null");
        if (fieldName == null || fieldName.isBlank()) {
            throw new IllegalArgumentException("fieldName must not be blank");
        }
        return (tenantId.value() + ":" + token.value() + ":" + fieldName.trim())
                .getBytes(StandardCharsets.UTF_8);
    }
}
