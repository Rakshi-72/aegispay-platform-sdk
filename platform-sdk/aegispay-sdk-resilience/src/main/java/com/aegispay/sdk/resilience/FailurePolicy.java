package com.aegispay.sdk.resilience;

/**
 * Explicit degradation posture when a critical synchronous dependency is unavailable or times out.
 */
public enum FailurePolicy {
    FAIL_CLOSED,
    SOFT_REVIEW,
    FAIL_OPEN
}
