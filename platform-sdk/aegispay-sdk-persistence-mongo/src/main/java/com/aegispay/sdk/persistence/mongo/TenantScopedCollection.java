package com.aegispay.sdk.persistence.mongo;

import com.aegispay.sdk.context.RequestContextHolder;
import com.mongodb.client.AggregateIterable;
import com.mongodb.client.ClientSession;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.InsertOneResult;
import com.mongodb.client.result.UpdateResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * Defense-in-depth MongoDB collection wrapper compensating for MongoDB's lack of native RLS.
 * Every read, write, delete, and aggregation automatically scopes to {@link RequestContextHolder#current()}.
 */
public final class TenantScopedCollection<T> {
    public static final String TENANT_FIELD = "tenantId";

    private final MongoCollection<T> delegate;

    public TenantScopedCollection(MongoCollection<T> delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
    }

    public FindIterable<T> find(Bson filter) {
        return delegate.find(scoped(filter));
    }

    public FindIterable<T> find(ClientSession session, Bson filter) {
        return delegate.find(session, scoped(filter));
    }

    public InsertOneResult insertOne(ClientSession session, T document) {
        enforceDocumentTenant(document);
        return delegate.insertOne(session, document);
    }

    public InsertOneResult insertOne(T document) {
        enforceDocumentTenant(document);
        return delegate.insertOne(document);
    }

    public UpdateResult updateOne(ClientSession session, Bson filter, Bson update) {
        return delegate.updateOne(session, scoped(filter), update);
    }

    public UpdateResult replaceOne(ClientSession session, Bson filter, T replacement, ReplaceOptions options) {
        enforceDocumentTenant(replacement);
        return delegate.replaceOne(session, scoped(filter), replacement, options);
    }

    public T findOneAndUpdate(ClientSession session, Bson filter, Bson update, FindOneAndUpdateOptions options) {
        return delegate.findOneAndUpdate(session, scoped(filter), update, options);
    }

    public DeleteResult deleteOne(ClientSession session, Bson filter) {
        return delegate.deleteOne(session, scoped(filter));
    }

    public long countDocuments(Bson filter) {
        return delegate.countDocuments(scoped(filter));
    }

    public AggregateIterable<T> aggregate(List<? extends Bson> pipeline) {
        List<Bson> scopedPipeline = new ArrayList<>(pipeline.size() + 1);
        scopedPipeline.add(Aggregates.match(tenantFilter()));
        scopedPipeline.addAll(pipeline);
        return delegate.aggregate(scopedPipeline);
    }

    Bson scoped(Bson filter) {
        return filter == null ? tenantFilter() : Filters.and(tenantFilter(), filter);
    }

    private Bson tenantFilter() {
        return Filters.eq(TENANT_FIELD, RequestContextHolder.current().tenantId().value());
    }

    private void enforceDocumentTenant(T document) {
        String currentTenant = RequestContextHolder.current().tenantId().value();
        if (document instanceof Document bsonDocument) {
            String documentTenant = bsonDocument.getString(TENANT_FIELD);
            if (documentTenant == null) {
                bsonDocument.put(TENANT_FIELD, currentTenant);
            } else if (!documentTenant.equals(currentTenant)) {
                throw new SecurityException(
                        "Cross-tenant write blocked: expected " + currentTenant + " got " + documentTenant);
            }
        }
    }
}
