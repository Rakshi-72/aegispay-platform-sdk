package com.aegispay.sdk.persistence.mongo;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.ValidationLevel;
import com.mongodb.client.model.ValidationOptions;
import java.time.Clock;
import java.util.Objects;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * Factory providing tenant-scoped collections and migration runners without exposing raw {@code MongoCollection} to services.
 */
public final class TenantScopedDatabase {
    private final MongoDatabase database;

    public TenantScopedDatabase(MongoDatabase database) {
        this.database = Objects.requireNonNull(database, "database must not be null");
    }

    public TenantScopedCollection<Document> collection(String name) {
        return new TenantScopedCollection<>(database.getCollection(name));
    }

    public void createCollectionIfAbsent(String name, Document jsonSchemaValidator, ValidationLevel level) {
        for (String existing : database.listCollectionNames()) {
            if (existing.equals(name)) {
                return;
            }
        }
        database.createCollection(name, new CreateCollectionOptions()
                .validationOptions(new ValidationOptions()
                        .validator(jsonSchemaValidator)
                        .validationLevel(level)));
    }

    public void createIndex(String collectionName, Bson keys) {
        database.getCollection(collectionName).createIndex(keys);
    }

    public void createIndex(String collectionName, Bson keys, IndexOptions options) {
        database.getCollection(collectionName).createIndex(keys, options);
    }

    public MongoMigrationRunner migrationRunner(String lockCollection, Clock clock) {
        return new MongoMigrationRunner(database, database.getCollection(lockCollection), clock);
    }

    public MongoDistributedLock distributedLock(String lockCollection, Clock clock) {
        return new MongoDistributedLock(database.getCollection(lockCollection), clock);
    }
}
