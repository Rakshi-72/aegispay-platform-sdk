package com.aegispay.sdk.apicompat;

import com.aegispay.sdk.core.ProblemDetail;
import java.util.Objects;

/**
 * Unchecked domain/API exception carrying an RFC 9457 {@link ProblemDetail}.
 */
@SuppressWarnings("serial")
public class ProblemException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final transient ProblemDetail problem;

    public ProblemException(ProblemDetail problem) {
        super(Objects.requireNonNull(problem, "problem must not be null").title() + ": " + problem.detail());
        this.problem = problem;
    }

    public ProblemException(ProblemDetail problem, Throwable cause) {
        super(Objects.requireNonNull(problem, "problem must not be null").title() + ": " + problem.detail(), cause);
        this.problem = problem;
    }

    public ProblemDetail problem() {
        return problem;
    }
}
