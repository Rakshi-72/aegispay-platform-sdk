package com.aegispay.sdk.persistence.mongo;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

/**
 * Opaque keyset pagination cursor and page container avoiding slow MongoDB {@code .skip()} scans.
 */
public final class CursorCodec {
    private static final String DELIMITER = "|";

    public record KeysetCursor(Instant createdAt, String id) {
        public KeysetCursor {
            Objects.requireNonNull(createdAt, "createdAt must not be null");
            Objects.requireNonNull(id, "id must not be null");
        }
    }

    public record CursorPage<T>(List<T> items, String nextCursor, boolean hasMore) {
        public CursorPage {
            items = List.copyOf(items);
        }
    }

    private CursorCodec() {}

    public static String encode(KeysetCursor cursor) {
        Objects.requireNonNull(cursor, "cursor must not be null");
        String rawPayload = cursor.createdAt().toEpochMilli() + DELIMITER + cursor.id();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(rawPayload.getBytes(StandardCharsets.UTF_8));
    }

    public static KeysetCursor decode(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("cursor must not be blank");
        }
        String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
        int delimiterIndex = decoded.indexOf(DELIMITER);
        if (delimiterIndex <= 0 || delimiterIndex == decoded.length() - 1) {
            throw new IllegalArgumentException("Malformed keyset cursor");
        }
        long epochMillis = Long.parseLong(decoded.substring(0, delimiterIndex));
        String id = decoded.substring(delimiterIndex + 1);
        return new KeysetCursor(Instant.ofEpochMilli(epochMillis), id);
    }
}
