package com.aegispay.sdk.context;

import com.aegispay.sdk.core.RequestContext;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Callable;

/**
 * Java 25 {@link ScopedValue} carrier for {@link RequestContext}.
 * Bounded dynamic lifetime prevents cross-request leaks on virtual or pooled threads.
 */
public final class RequestContextHolder {
    private static final ScopedValue<RequestContext> CURRENT = ScopedValue.newInstance();

    private RequestContextHolder() {}

    public static Optional<RequestContext> currentOptional() {
        return CURRENT.isBound() ? Optional.of(CURRENT.get()) : Optional.empty();
    }

    public static RequestContext current() {
        if (!CURRENT.isBound()) {
            throw new IllegalStateException("No RequestContext bound in current ScopedValue scope");
        }
        return CURRENT.get();
    }

    public static void runWith(RequestContext context, Runnable action) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(action, "action must not be null");
        ScopedValue.where(CURRENT, context).run(() -> {
            MdcBridge mdcBridge = MdcBridge.open(context);
            try {
                action.run();
            } finally {
                mdcBridge.close();
            }
        });
    }

    public static <T> T callWith(RequestContext context, Callable<T> action) throws Exception {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(action, "action must not be null");
        return ScopedValue.where(CURRENT, context).call(() -> {
            MdcBridge mdcBridge = MdcBridge.open(context);
            try {
                return action.call();
            } finally {
                mdcBridge.close();
            }
        });
    }
}
