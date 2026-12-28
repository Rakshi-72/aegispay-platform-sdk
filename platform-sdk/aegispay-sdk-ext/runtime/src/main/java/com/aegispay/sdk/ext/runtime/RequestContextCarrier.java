package com.aegispay.sdk.ext.runtime;

import com.aegispay.sdk.core.IdGenerator;
import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.core.TenantId;
import jakarta.enterprise.context.RequestScoped;
import java.util.Locale;

@RequestScoped
public class RequestContextCarrier {
    private static final TenantId DEFAULT_DEV_TENANT = new TenantId("default-dev");

    private RequestContext context;

    public void set(RequestContext context) {
        this.context = context;
    }

    public RequestContext getOrDefault() {
        if (context != null) {
            return context;
        }
        String generatedId = IdGenerator.newId();
        return new RequestContext(DEFAULT_DEV_TENANT, generatedId, null, generatedId, "system", "v1", null, Locale.ROOT);
    }
}
