package com.aegispay.sdk.core;

import java.util.Objects;
import java.util.function.Function;

/**
 * Explicit outcome type for domain operations where failure is an expected control path.
 */
public sealed interface Result<T, E> permits Result.Ok, Result.Err {

    record Ok<T, E>(T value) implements Result<T, E> {
        public Ok {
            Objects.requireNonNull(value, "Ok value must not be null");
        }
    }

    record Err<T, E>(E error) implements Result<T, E> {
        public Err {
            Objects.requireNonNull(error, "Err value must not be null");
        }
    }

    static <T, E> Result<T, E> ok(T value) {
        return new Ok<>(value);
    }

    static <T, E> Result<T, E> err(E error) {
        return new Err<>(error);
    }

    default boolean isOk() {
        return this instanceof Ok<T, E>;
    }

    default <U> Result<U, E> map(Function<? super T, ? extends U> mapper) {
        Objects.requireNonNull(mapper, "mapper must not be null");
        return switch (this) {
            case Ok<T, E>(T value) -> Result.ok(mapper.apply(value));
            case Err<T, E>(E error) -> Result.err(error);
        };
    }

    default <U> U fold(
            Function<? super T, ? extends U> onOk, Function<? super E, ? extends U> onErr) {
        Objects.requireNonNull(onOk, "onOk must not be null");
        Objects.requireNonNull(onErr, "onErr must not be null");
        return switch (this) {
            case Ok<T, E>(T value) -> onOk.apply(value);
            case Err<T, E>(E error) -> onErr.apply(error);
        };
    }
}
