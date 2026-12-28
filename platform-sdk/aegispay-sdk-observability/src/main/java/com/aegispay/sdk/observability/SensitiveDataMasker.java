package com.aegispay.sdk.observability;

import java.util.regex.Pattern;

/**
 * Redacts sensitive tokens, API keys, emails, and card PANs before emitting logs or audit metadata.
 */
public final class SensitiveDataMasker {
    private static final Pattern API_KEY = Pattern.compile("\\bap_(live|test)_[A-Za-z0-9_]{6,}\\b");
    private static final Pattern BEARER = Pattern.compile("(?i)\\bBearer\\s+[A-Za-z0-9._-]+\\b");
    private static final Pattern CARD_PAN = Pattern.compile("\\b(\\d{6})\\d{3,9}(\\d{4})\\b");
    private static final Pattern EMAIL = Pattern.compile("\\b([A-Za-z0-9._%+-])[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b");

    private SensitiveDataMasker() {}

    public static String mask(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String result = BEARER.matcher(input).replaceAll("Bearer [REDACTED]");
        result = API_KEY.matcher(result).replaceAll("ap_$1_[REDACTED]");
        result = CARD_PAN.matcher(result).replaceAll("$1******$2");
        result = EMAIL.matcher(result).replaceAll("$1***$2");
        return result;
    }
}
