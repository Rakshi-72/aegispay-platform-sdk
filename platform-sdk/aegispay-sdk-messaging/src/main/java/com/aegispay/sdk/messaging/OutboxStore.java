package com.aegispay.sdk.messaging;

import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * MongoDB Transactional Outbox backed by {@code outbox_events}.
 * Writers enqueue inside their business ACID transaction; multi-replica relays lease rows via {@code findOneAndUpdate}.
 */
public final class OutboxStore {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_LEASED = "LEASED";
    public static final String STATUS_SENT = "SENT";
    public static final String STATUS_DEAD = "DEAD";

    public record OutboxMessage(
            String eventId,
            String tenantId,
            String topic,
            String partitionKey,
            String eventType,
            int schemaVersion,
            byte[] payload,
            Map<String, String> headers) {
        public OutboxMessage {
            headers = (headers == null) ? Map.of() : Map.copyOf(headers);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof OutboxMessage that)) {
                return false;
            }
            return schemaVersion == that.schemaVersion
                    && Objects.equals(eventId, that.eventId)
                    && Objects.equals(tenantId, that.tenantId)
                    && Objects.equals(topic, that.topic)
                    && Objects.equals(partitionKey, that.partitionKey)
                    && Objects.equals(eventType, that.eventType)
                    && Arrays.equals(payload, that.payload)
                    && Objects.equals(headers, that.headers);
        }

        @Override
        public int hashCode() {
            int result = Objects.hash(eventId, tenantId, topic, partitionKey, eventType, schemaVersion, headers);
            return 31 * result + Arrays.hashCode(payload);
        }

        @Override
        public String toString() {
            return "OutboxMessage[eventId=" + eventId
                    + ", tenantId=" + tenantId
                    + ", topic=" + topic
                    + ", partitionKey=" + partitionKey
                    + ", eventType=" + eventType
                    + ", schemaVersion=" + schemaVersion
                    + ", payloadBytes=" + (payload == null ? 0 : payload.length)
                    + ", headers=" + headers + "]";
        }
    }

    private final MongoCollection<Document> outboxCollection;
    private final Clock clock;

    public OutboxStore(MongoCollection<Document> outboxCollection, Clock clock) {
        this.outboxCollection = Objects.requireNonNull(outboxCollection, "outboxCollection must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public static OutboxStore from(MongoDatabase database, String collectionName, Clock clock) {
        return new OutboxStore(database.getCollection(collectionName), clock);
    }

    public void enqueue(ClientSession session, OutboxMessage outboxMessage) {
        Instant now = clock.instant();
        Document outboxDocument = new Document("_id", outboxMessage.eventId())
                .append("tenantId", outboxMessage.tenantId())
                .append("topic", outboxMessage.topic())
                .append("partitionKey", outboxMessage.partitionKey())
                .append("eventType", outboxMessage.eventType())
                .append("schemaVersion", outboxMessage.schemaVersion())
                .append("payloadBase64", Base64.getEncoder().encodeToString(outboxMessage.payload()))
                .append("headers", new Document(outboxMessage.headers()))
                .append("status", STATUS_PENDING)
                .append("attempts", 0)
                .append("nextAttemptAt", Date.from(now))
                .append("createdAt", Date.from(now));
        outboxCollection.insertOne(session, outboxDocument);
    }

    public List<OutboxMessage> claimPending(String workerId, Duration lease, int batchSize) {
        List<OutboxMessage> claimed = new ArrayList<>(batchSize);
        Instant now = clock.instant();
        Date nowDate = Date.from(now);
        Date leaseUntil = Date.from(now.plus(lease));

        Bson filter = Filters.or(
                Filters.and(Filters.eq("status", STATUS_PENDING), Filters.lte("nextAttemptAt", nowDate)),
                Filters.and(Filters.eq("status", STATUS_LEASED), Filters.lte("leaseUntil", nowDate)));
        Bson update = Updates.combine(
                Updates.set("status", STATUS_LEASED),
                Updates.set("leaseOwner", workerId),
                Updates.set("leaseUntil", leaseUntil));
        FindOneAndUpdateOptions claimOptions = new FindOneAndUpdateOptions()
                .sort(Sorts.ascending("createdAt"))
                .returnDocument(ReturnDocument.AFTER);

        for (int i = 0; i < batchSize; i++) {
            Document outboxDocument = outboxCollection.findOneAndUpdate(filter, update, claimOptions);
            if (outboxDocument == null) {
                break;
            }
            claimed.add(toMessage(outboxDocument));
        }
        return claimed;
    }

    public void markSent(String eventId) {
        outboxCollection.updateOne(
                Filters.eq("_id", eventId),
                Updates.combine(
                        Updates.set("status", STATUS_SENT),
                        Updates.set("sentAt", Date.from(clock.instant())),
                        Updates.unset("leaseOwner"),
                        Updates.unset("leaseUntil")));
    }

    /**
     * Records a failed publish using the persisted attempt count as the source of truth.
     *
     * @param currentAttempt retained for source compatibility with older relay implementations;
     *                       persisted attempts are incremented atomically and this value is only a fallback.
     */
    public void markFailed(String eventId, int currentAttempt, int maxAttempts, Duration backoff, String error) {
        Instant nextAttempt = clock.instant().plus(backoff);
        Document updated = outboxCollection.findOneAndUpdate(
                Filters.eq("_id", eventId),
                Updates.combine(
                        Updates.inc("attempts", 1),
                        Updates.set("status", STATUS_PENDING),
                        Updates.set("nextAttemptAt", Date.from(nextAttempt)),
                        Updates.set("lastError", error),
                        Updates.unset("leaseOwner"),
                        Updates.unset("leaseUntil")),
                new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER));

        if (updated == null) {
            return;
        }
        int attempts = updated.getInteger("attempts", currentAttempt);
        if (attempts >= maxAttempts) {
            // nextAttemptAt is in the future, so another relay cannot claim this row
            // between the increment above and this status transition.
            outboxCollection.updateOne(
                    Filters.and(Filters.eq("_id", eventId), Filters.eq("attempts", attempts)),
                    Updates.set("status", STATUS_DEAD));
        }
    }

    @SuppressWarnings("unchecked")
    private OutboxMessage toMessage(Document outboxDocument) {
        Document headersDocument = outboxDocument.get("headers", Document.class);
        Map<String, String> headers = new java.util.HashMap<>();
        if (headersDocument != null) {
            headersDocument.forEach((headerName, headerValue) -> headers.put(headerName, String.valueOf(headerValue)));
        }
        return new OutboxMessage(
                outboxDocument.getString("_id"),
                outboxDocument.getString("tenantId"),
                outboxDocument.getString("topic"),
                outboxDocument.getString("partitionKey"),
                outboxDocument.getString("eventType"),
                outboxDocument.getInteger("schemaVersion", 1),
                Base64.getDecoder().decode(outboxDocument.getString("payloadBase64")),
                headers);
    }
}
