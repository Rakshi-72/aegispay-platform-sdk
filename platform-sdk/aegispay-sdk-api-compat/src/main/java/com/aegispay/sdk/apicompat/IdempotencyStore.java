package com.aegispay.sdk.apicompat;

import com.aegispay.sdk.core.TenantId;
import java.time.Duration;
import java.util.Objects;

/**
 * SPI for idempotent mutation handling combining fast cache lookup with durable storage.
 */
public interface IdempotencyStore {

    record StoredResponse(int statusCode, String bodyJson, String requestHash) {
        public StoredResponse {
            Objects.requireNonNull(bodyJson, "bodyJson must not be null");
            Objects.requireNonNull(requestHash, "requestHash must not be null");
        }
    }

    sealed interface AcquireResult permits AcquireResult.Acquired, AcquireResult.Replay, AcquireResult.PayloadMismatch, AcquireResult.InFlight {
        record Acquired() implements AcquireResult {}
        record Replay(StoredResponse response) implements AcquireResult {}
        record PayloadMismatch() implements AcquireResult {}
        record InFlight() implements AcquireResult {}
    }

    AcquireResult tryAcquire(TenantId tenantId, String idempotencyKey, String requestHash, Duration ttl);

    void complete(TenantId tenantId, String idempotencyKey, StoredResponse response, Duration ttl);

    void abort(TenantId tenantId, String idempotencyKey);
}
