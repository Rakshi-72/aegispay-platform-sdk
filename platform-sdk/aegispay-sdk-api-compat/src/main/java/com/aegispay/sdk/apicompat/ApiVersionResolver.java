package com.aegispay.sdk.apicompat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves API version deterministically from URI path prefix ({@code /v1/...}) or {@code Accept-Version} header.
 */
public final class ApiVersionResolver {
    private static final Pattern URI_VERSION = Pattern.compile("^/(v\\d+)(?:/|$)");
    private static final Pattern HEADER_VERSION = Pattern.compile("^(v\\d+)$");

    private ApiVersionResolver() {}

    public static String resolve(String requestPath, String acceptVersionHeader) {
        if (requestPath != null) {
            Matcher uriMatcher = URI_VERSION.matcher(requestPath);
            if (uriMatcher.find()) {
                return uriMatcher.group(1);
            }
        }
        if (acceptVersionHeader != null) {
            String trimmed = acceptVersionHeader.trim();
            if (HEADER_VERSION.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return "v1";
    }
}
