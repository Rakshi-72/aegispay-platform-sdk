package com.aegispay.sdk.persistence.mongo;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.bson.Document;

/**
 * Lazy read-time BSON document upcaster enabling backward-compatible schema evolution without blocking reads.
 */
public final class UpcasterChain {
    public static final String SCHEMA_VERSION_FIELD = "schemaVersion";

    public interface DocumentUpcaster {
        int sourceVersion();

        Document upcast(Document document);
    }

    private final List<DocumentUpcaster> orderedUpcasters;

    public UpcasterChain(List<DocumentUpcaster> upcasters) {
        Objects.requireNonNull(upcasters, "upcasters must not be null");
        this.orderedUpcasters = upcasters.stream()
                .sorted(Comparator.comparingInt(DocumentUpcaster::sourceVersion))
                .toList();
    }

    public Document upcastToLatest(Document raw) {
        Objects.requireNonNull(raw, "raw document must not be null");
        Document current = new Document(raw);
        int version = current.getInteger(SCHEMA_VERSION_FIELD, 1);
        for (DocumentUpcaster upcaster : orderedUpcasters) {
            if (upcaster.sourceVersion() == version) {
                current = upcaster.upcast(current);
                version++;
                current.put(SCHEMA_VERSION_FIELD, version);
            }
        }
        return current;
    }
}
