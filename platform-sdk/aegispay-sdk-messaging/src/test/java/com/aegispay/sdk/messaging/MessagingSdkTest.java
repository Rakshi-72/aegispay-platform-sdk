package com.aegispay.sdk.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import com.aegispay.sdk.core.RequestContext;
import com.aegispay.sdk.core.TenantId;
import com.mongodb.MongoWriteException;
import com.mongodb.ServerAddress;
import com.mongodb.WriteError;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoCollection;
import java.time.Clock;
import java.time.Duration;
import java.util.Collections;
import java.util.Locale;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.bson.BsonDocument;
import org.bson.Document;
import org.junit.jupiter.api.Test;

class MessagingSdkTest {

    @Test
    void propagatesRequestContextAcrossKafkaHeaders() {
        RequestContext original = new RequestContext(
                new TenantId("merchant-01"), "corr-42", "cause-1", "req-9", "user-1", "v2", null, Locale.ROOT);
        RecordHeaders headers = new RecordHeaders();

        KafkaContextHeaders.inject(original, headers);
        RequestContext restored = KafkaContextHeaders.extract(headers, "evt-fallback");

        assertEquals("merchant-01", restored.tenantId().value());
        assertEquals("corr-42", restored.correlationId());
        assertEquals("cause-1", restored.causationId());
        assertEquals("v2", restored.apiVersion());
    }

    @Test
    void routesRetriesToExponentialTopicsThenDlq() {
        assertEquals(RetryTopicPolicy.RETRY_1M, RetryTopicPolicy.nextRoute(1).topic());
        assertEquals(Duration.ofMinutes(10), RetryTopicPolicy.nextRoute(2).delay());
        assertEquals(RetryTopicPolicy.RETRY_1H, RetryTopicPolicy.nextRoute(3).topic());
        var dlq = RetryTopicPolicy.nextRoute(4);
        assertEquals(RetryTopicPolicy.DLQ, dlq.topic());
        assertTrue(dlq.deadLetter());
    }

    @Test
    @SuppressWarnings("unchecked")
    void inboxDeduplicatorReturnsFalseOnMongoDuplicateKeyError() {
        MongoCollection<Document> inbox = mock(MongoCollection.class);
        ClientSession session = mock(ClientSession.class);
        MongoWriteException dupKey = new MongoWriteException(
                new WriteError(11000, "E11000 duplicate key", new BsonDocument()),
                new ServerAddress(),
                Collections.emptySet());
        doThrow(dupKey).when(inbox).insertOne(any(ClientSession.class), any(Document.class));

        InboxDeduplicator dedup = new InboxDeduplicator(inbox, Clock.systemUTC());
        assertFalse(dedup.tryClaim(session, "ledger-consumer", "evt-1", "merchant-01"));
    }
}
