package com.aegispay.sdk.ext.runtime;

import com.aegispay.sdk.context.RequestContextHolder;
import com.aegispay.sdk.core.RequestContext;
import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

@WithRequestContext
@Interceptor
@Priority(Interceptor.Priority.PLATFORM_BEFORE)
public class RequestContextInterceptor {

    @Inject
    Instance<RequestContextCarrier> carrier;

    @AroundInvoke
    public Object bindContext(InvocationContext invocation) throws Exception {
        if (RequestContextHolder.currentOptional().isPresent()) {
            return invocation.proceed();
        }
        RequestContext requestContext = carrier.isResolvable()
                ? carrier.get().getOrDefault()
                : new RequestContextCarrier().getOrDefault();
        return RequestContextHolder.callWith(requestContext, invocation::proceed);
    }
}
