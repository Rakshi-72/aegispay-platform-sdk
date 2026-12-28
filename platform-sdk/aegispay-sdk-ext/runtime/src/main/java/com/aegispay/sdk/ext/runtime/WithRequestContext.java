package com.aegispay.sdk.ext.runtime;

import jakarta.interceptor.InterceptorBinding;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Binds the current request's {@link com.aegispay.sdk.core.RequestContext} into Java 25
 * {@code ScopedValue} and MDC for the full invocation (including virtual-thread work).
 */
@Inherited
@InterceptorBinding
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface WithRequestContext {}
