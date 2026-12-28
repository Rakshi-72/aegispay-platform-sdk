package com.aegispay.sdk.security;

import java.util.Arrays;
import java.util.Objects;

/**
 * KMS / HSM boundary wrapping and unwrapping per-subject Data Encryption Keys (DEKs)
 * with a Key Encryption Key (KEK) so DEKs never sit in plaintext in the vault database.
 */
public interface KeyWrapper {

    record WrappedKey(String keyId, byte[] ciphertext) {
        public WrappedKey {
            if (keyId == null || keyId.isBlank()) {
                throw new IllegalArgumentException("keyId must not be blank");
            }
            Objects.requireNonNull(ciphertext, "ciphertext must not be null");
            if (ciphertext.length == 0) {
                throw new IllegalArgumentException("ciphertext must not be empty");
            }
            ciphertext = ciphertext.clone();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof WrappedKey that)) {
                return false;
            }
            return Objects.equals(keyId, that.keyId) && Arrays.equals(ciphertext, that.ciphertext);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hashCode(keyId) + Arrays.hashCode(ciphertext);
        }

        @Override
        public String toString() {
            return "WrappedKey[keyId=" + keyId + ", ciphertextBytes=" + ciphertext.length + "]";
        }
    }

    WrappedKey wrap(byte[] rawDataKey);

    byte[] unwrap(WrappedKey wrappedKey);
}
