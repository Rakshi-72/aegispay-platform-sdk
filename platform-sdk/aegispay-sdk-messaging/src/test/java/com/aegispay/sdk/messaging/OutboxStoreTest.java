package com.aegispay.sdk.messaging;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;

class OutboxStoreTest {

    @Test
    void incrementsPersistedAttemptCountAndMarksDeadAtConfiguredLimit() {
        MongoCollection<Document> collection = org.mockito.Mockito.mock(MongoCollection.class);
        when(collection.findOneAndUpdate(
                        any(Bson.class), any(Bson.class), any(FindOneAndUpdateOptions.class)))
                .thenReturn(new Document("attempts", 5));
        OutboxStore store = new OutboxStore(
                collection, Clock.fixed(Instant.parse("2026-12-29T00:00:00Z"), ZoneOffset.UTC));

        assertDoesNotThrow(() -> store.markFailed(
                "event-1", 1, 5, Duration.ofSeconds(5), "broker unavailable"));

        verify(collection).updateOne(any(Bson.class), any(Bson.class));
    }

    @Test
    void doesNotDeadLetterBeforePersistedAttemptLimit() {
        MongoCollection<Document> collection = org.mockito.Mockito.mock(MongoCollection.class);
        when(collection.findOneAndUpdate(
                        any(Bson.class), any(Bson.class), any(FindOneAndUpdateOptions.class)))
                .thenReturn(new Document("attempts", 2));
        OutboxStore store = new OutboxStore(
                collection, Clock.fixed(Instant.parse("2026-12-29T00:00:00Z"), ZoneOffset.UTC));

        assertDoesNotThrow(() -> store.markFailed(
                "event-1", 1, 5, Duration.ofSeconds(5), "broker unavailable"));

        verify(collection, never()).updateOne(any(Bson.class), any(Bson.class));
    }
}
