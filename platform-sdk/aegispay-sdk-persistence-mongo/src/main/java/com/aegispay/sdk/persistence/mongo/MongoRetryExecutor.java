package com.aegispay.sdk.persistence.mongo;

import com.mongodb.MongoException;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Callable;

/**
 * Bounded retry helper for MongoDB {@code TransientTransactionError} and {@code WriteConflict} (code 112).
 */
public final class MongoRetryExecutor {
    private static final int WRITE_CONFLICT_CODE = 112;

    private final int maxAttempts;
    private final Duration baseBackoff;

    public MongoRetryExecutor(int maxAttempts, Duration baseBackoff) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be >= 1");
        }
        this.maxAttempts = maxAttempts;
        this.baseBackoff = Objects.requireNonNull(baseBackoff, "baseBackoff must not be null");
    }

    public <T> T execute(Callable<T> operation) throws Exception {
        Objects.requireNonNull(operation, "operation must not be null");
        for (int attempt = 1; ; attempt++) {
            try {
                return operation.call();
            } catch (MongoException mongoException) {
                if (attempt >= maxAttempts || !isRetryable(mongoException)) {
                    throw mongoException;
                }
                Thread.sleep(baseBackoff.toMillis() * attempt);
            }
        }
    }

    public static boolean isRetryable(MongoException mongoException) {
        return mongoException.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)
                || mongoException.hasErrorLabel(MongoException.UNKNOWN_TRANSACTION_COMMIT_RESULT_LABEL)
                || mongoException.getCode() == WRITE_CONFLICT_CODE;
    }
}
