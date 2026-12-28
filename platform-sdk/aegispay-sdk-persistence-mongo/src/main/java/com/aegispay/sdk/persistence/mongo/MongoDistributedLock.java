package com.aegispay.sdk.persistence.mongo;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Updates;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * Atomic lease-based distributed lock backed by MongoDB {@code distributed_locks} collection.
 * Replaces PostgreSQL advisory locks / ShedLock for multi-replica reconciliation & outbox workers.
 */
public final class MongoDistributedLock {
    private final MongoCollection<Document> locksCollection;
    private final Clock clock;

    public MongoDistributedLock(MongoCollection<Document> locksCollection, Clock clock) {
        this.locksCollection = Objects.requireNonNull(locksCollection, "locksCollection must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public boolean tryAcquire(String lockName, String ownerId, Duration lease) {
        Instant now = clock.instant();
        Date leaseUntil = Date.from(now.plus(lease));
        Bson filter = Filters.and(
                Filters.eq("_id", lockName),
                Filters.or(
                        Filters.lte("leaseUntil", Date.from(now)),
                        Filters.eq("ownerId", ownerId)));
        Bson update = Updates.combine(
                Updates.setOnInsert("_id", lockName),
                Updates.set("ownerId", ownerId),
                Updates.set("leaseUntil", leaseUntil));
        FindOneAndUpdateOptions updateOptions = new FindOneAndUpdateOptions()
                .upsert(true)
                .returnDocument(ReturnDocument.AFTER);
        try {
            Document acquired = locksCollection.findOneAndUpdate(filter, update, updateOptions);
            return acquired != null && ownerId.equals(acquired.getString("ownerId"));
        } catch (MongoWriteException writeException) {
            if (writeException.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                return false;
            }
            throw writeException;
        }
    }

    public void release(String lockName, String ownerId) {
        locksCollection.deleteOne(Filters.and(Filters.eq("_id", lockName), Filters.eq("ownerId", ownerId)));
    }
}
