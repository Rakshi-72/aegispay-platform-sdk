package com.aegispay.sdk.messaging;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import java.time.Clock;
import java.util.Date;
import java.util.Objects;
import org.bson.Document;

/**
 * MongoDB Inbox deduplicator backed by a unique index on {@code { consumerName: 1, eventId: 1 }}.
 * Converts Kafka at-least-once delivery into effectively-once business state mutations.
 */
public final class InboxDeduplicator {
    private final MongoCollection<Document> inboxCollection;
    private final Clock clock;

    public InboxDeduplicator(MongoCollection<Document> inboxCollection, Clock clock) {
        this.inboxCollection = Objects.requireNonNull(inboxCollection, "inboxCollection must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public static InboxDeduplicator from(MongoDatabase database, String collectionName, Clock clock) {
        return new InboxDeduplicator(database.getCollection(collectionName), clock);
    }

    /**
     * Attempts to record event processing inside the caller's active MongoDB transaction.
     *
     * @return {@code true} if this event is new; {@code false} if already processed (E11000 duplicate key).
     */
    public boolean tryClaim(ClientSession session, String consumerName, String eventId, String tenantId) {
        Document marker = new Document("_id", consumerName + ":" + eventId)
                .append("consumerName", consumerName)
                .append("eventId", eventId)
                .append("tenantId", tenantId)
                .append("processedAt", Date.from(clock.instant()));
        try {
            inboxCollection.insertOne(session, marker);
            return true;
        } catch (MongoWriteException writeException) {
            if (writeException.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                return false;
            }
            throw writeException;
        }
    }
}
