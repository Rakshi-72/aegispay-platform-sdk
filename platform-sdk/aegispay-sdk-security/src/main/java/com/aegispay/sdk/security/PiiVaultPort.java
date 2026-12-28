package com.aegispay.sdk.security;

import com.aegispay.sdk.core.TenantId;
import java.util.Objects;
import java.util.Optional;

/**
 * Swappable boundary port for an external PII Vault / Tokenization Bank
 * (e.g., self-hosted {@code aegispay-pii-vault-soa-svc}, HashiCorp Vault, or Skyflow).
 */
public interface PiiVaultPort {

    record TokenizedRecord(PiiToken token, String blindIndex) {
        public TokenizedRecord {
            Objects.requireNonNull(token, "token must not be null");
            if (blindIndex == null || blindIndex.isBlank()) {
                throw new IllegalArgumentException("blindIndex must not be blank");
            }
        }
    }

    record DetokenizeRequest(TenantId tenantId, PiiToken token, String purpose, String correlationId) {
        public DetokenizeRequest {
            Objects.requireNonNull(tenantId, "tenantId must not be null");
            Objects.requireNonNull(token, "token must not be null");
            if (purpose == null || purpose.isBlank()) {
                throw new IllegalArgumentException("Detokenize purpose must not be blank");
            }
            if (correlationId == null || correlationId.isBlank()) {
                throw new IllegalArgumentException("correlationId must not be blank");
            }
        }
    }

    TokenizedRecord tokenize(TenantId tenantId, String fieldName, String plaintextValue, String correlationId);

    Optional<String> findTokenByBlindIndex(TenantId tenantId, String fieldName, String blindIndex);

    Optional<String> detokenize(DetokenizeRequest request);

    void cryptoShred(TenantId tenantId, PiiToken token, String reason, String correlationId);
}
