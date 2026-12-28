package com.aegispay.sdk.ext.runtime;

import com.aegispay.sdk.apicompat.DeprecationPolicy;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;
import java.time.Instant;

@Provider
public class DeprecationHeaderFilter implements ContainerResponseFilter {

    @Inject
    AegisSdkConfig config;

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
        if (!config.deprecationEnabled() || config.deprecationDate().isEmpty() || config.sunsetDate().isEmpty()) {
            return;
        }
        String rawPath = requestContext.getUriInfo().getPath();
        String path = rawPath.startsWith("/") ? rawPath : "/" + rawPath;
        if (!path.startsWith("/v1/")) {
            return;
        }
        DeprecationPolicy policy = new DeprecationPolicy(
                Instant.parse(config.deprecationDate().get()),
                Instant.parse(config.sunsetDate().get()),
                config.successorUri().orElse(null));
        policy.toHeaders().forEach((headerName, headerValue) ->
                responseContext.getHeaders().putSingle(headerName, headerValue));
    }
}
