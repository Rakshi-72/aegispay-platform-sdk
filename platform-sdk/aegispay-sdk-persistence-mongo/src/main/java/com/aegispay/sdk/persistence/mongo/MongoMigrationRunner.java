package com.aegispay.sdk.persistence.mongo;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.bson.Document;

/**
 * Lightweight, native-image friendly MongoDB schema migration runner.
 * Coordinates multi-replica execution via {@link MongoDistributedLock} and records history in {@code _schema_migrations}.
 */
public final class MongoMigrationRunner {
    public static final String COLLECTION = "_schema_migrations";

    public record MigrationStep(int version, String description, Consumer<MongoDatabase> action) {
        public MigrationStep {
            if (version < 1) {
                throw new IllegalArgumentException("Migration version must be >= 1");
            }
            Objects.requireNonNull(description, "description must not be null");
            Objects.requireNonNull(action, "action must not be null");
        }
    }

    private final MongoDatabase database;
    private final MongoDistributedLock lock;
    private final Clock clock;

    public MongoMigrationRunner(MongoDatabase database, MongoCollection<Document> lockCollection, Clock clock) {
        this.database = Objects.requireNonNull(database, "database must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.lock = new MongoDistributedLock(lockCollection, clock);
    }

    public int applyPending(String workerId, List<MigrationStep> steps) {
        Objects.requireNonNull(steps, "steps must not be null");
        if (!lock.tryAcquire("schema-migration:" + database.getName(), workerId, Duration.ofMinutes(2))) {
            return 0;
        }
        try {
            MongoCollection<Document> history = database.getCollection(COLLECTION);
            int applied = 0;
            List<MigrationStep> ordered = steps.stream()
                    .sorted(Comparator.comparingInt(MigrationStep::version))
                    .toList();
            for (MigrationStep step : ordered) {
                if (history.countDocuments(Filters.eq("_id", step.version())) == 0) {
                    step.action().accept(database);
                    history.insertOne(new Document("_id", step.version())
                            .append("description", step.description())
                            .append("appliedAt", Date.from(clock.instant())));
                    applied++;
                }
            }
            return applied;
        } finally {
            lock.release("schema-migration:" + database.getName(), workerId);
        }
    }
}
