package com.aegispay.sdk.persistence.mongo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aegispay.sdk.context.RequestContextHolder;
import com.aegispay.sdk.core.Money;
import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.core.TenantId;
import com.mongodb.MongoException;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.Document;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MongoPersistenceSdkTest {

    @Test
    void encodesAndDecodesMoneyUsingDecimal128() {
        MoneyCodec codec = new MoneyCodec();
        BsonDocument target = new BsonDocument();
        try (BsonDocumentWriter writer = new BsonDocumentWriter(target)) {
            codec.encode(writer, Money.of("48.50", "USD"), EncoderContext.builder().build());
        }
        assertTrue(target.get("amount").isDecimal128());
        assertEquals("USD", target.getString("currency").getValue());

        Money decoded;
        try (BsonDocumentReader reader = new BsonDocumentReader(target)) {
            decoded = codec.decode(reader, DecoderContext.builder().build());
        }
        assertEquals(Money.of("48.50", "USD"), decoded);
    }

    @Test
    @SuppressWarnings("unchecked")
    void enforcesTenantIsolationOnQueriesAndWrites() throws Exception {
        MongoCollection<Document> raw = mock(MongoCollection.class);
        FindIterable<Document> iterable = mock(FindIterable.class);
        when(raw.find(any(org.bson.conversions.Bson.class))).thenReturn(iterable);

        TenantScopedCollection<Document> scoped = new TenantScopedCollection<>(raw);
        RequestContext ctx = new RequestContext(
                new TenantId("merchant-01"), "corr-1", null, "req-1", "u1", "v1", null, null);

        RequestContextHolder.runWith(ctx, () -> {
            scoped.find(Filters.eq("status", "CAPTURED"));
            ArgumentCaptor<org.bson.conversions.Bson> captor =
                    ArgumentCaptor.forClass(org.bson.conversions.Bson.class);
            verify(raw).find(captor.capture());
            assertTrue(captor.getValue().toBsonDocument().toJson().contains("merchant-01"));

            Document crossTenant = new Document("tenantId", "merchant-99");
            assertThrows(SecurityException.class, () -> scoped.insertOne(crossTenant));
        });
    }

    @Test
    void upcastsOldSchemaDocumentsAndRoundTripsCursors() {
        UpcasterChain chain = new UpcasterChain(List.of(
                new UpcasterChain.DocumentUpcaster() {
                    @Override
                    public int sourceVersion() {
                        return 1;
                    }

                    @Override
                    public Document upcast(Document doc) {
                        doc.put("feeModel", "STANDARD");
                        return doc;
                    }
                }));

        Document upgraded = chain.upcastToLatest(new Document("paymentId", "pay-1"));
        assertEquals(2, upgraded.getInteger("schemaVersion"));
        assertEquals("STANDARD", upgraded.getString("feeModel"));

        var cursor = new CursorCodec.KeysetCursor(Instant.ofEpochMilli(1_700_000_000_123L), "pay-99");
        assertEquals(cursor, CursorCodec.decode(CursorCodec.encode(cursor)));
    }

    @Test
    void retriesTransientMongoTransactionError() throws Exception {
        MongoRetryExecutor executor = new MongoRetryExecutor(3, Duration.ofMillis(1));
        AtomicInteger attempts = new AtomicInteger();

        String result = executor.execute(() -> {
            if (attempts.incrementAndGet() < 2) {
                MongoException transientErr = new MongoException("WriteConflict");
                transientErr.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
                throw transientErr;
            }
            return "committed";
        });
        assertEquals("committed", result);
        assertEquals(2, attempts.get());
    }

    @Test
    @SuppressWarnings("unchecked")
    void appliesOnlyUnappliedMongoMigrationsUnderLock() {
        MongoDatabase db = mock(MongoDatabase.class);
        MongoCollection<Document> locks = mock(MongoCollection.class);
        MongoCollection<Document> history = mock(MongoCollection.class);
        when(db.getName()).thenReturn("payments_db");
        when(db.getCollection(MongoMigrationRunner.COLLECTION)).thenReturn(history);
        when(locks.findOneAndUpdate(
                        any(org.bson.conversions.Bson.class),
                        any(org.bson.conversions.Bson.class),
                        any(FindOneAndUpdateOptions.class)))
                .thenReturn(new Document("ownerId", "pod-1"));
        when(history.countDocuments(Filters.eq("_id", 1))).thenReturn(1L);
        when(history.countDocuments(Filters.eq("_id", 2))).thenReturn(0L);

        AtomicBoolean ranV1 = new AtomicBoolean(false);
        AtomicBoolean ranV2 = new AtomicBoolean(false);
        var runner = new MongoMigrationRunner(db, locks, Clock.systemUTC());
        int applied = runner.applyPending("pod-1", List.of(
                new MongoMigrationRunner.MigrationStep(1, "init", d -> ranV1.set(true)),
                new MongoMigrationRunner.MigrationStep(2, "indexes", d -> ranV2.set(true))));

        assertEquals(1, applied);
        assertTrue(!ranV1.get() && ranV2.get());
        verify(history).insertOne(any(Document.class));
    }
}
