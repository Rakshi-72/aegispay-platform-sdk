package com.aegispay.sdk.persistence.mongo;

import com.aegispay.sdk.core.Money;
import java.math.BigDecimal;
import java.util.Currency;
import org.bson.BsonReader;
import org.bson.BsonType;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.types.Decimal128;

/**
 * BSON codec persisting {@link Money} as exact {@code Decimal128} + ISO-4217 currency code.
 */
public final class MoneyCodec implements Codec<Money> {

    @Override
    public void encode(BsonWriter writer, Money value, EncoderContext encoderContext) {
        writer.writeStartDocument();
        writer.writeDecimal128("amount", new Decimal128(value.amount()));
        writer.writeString("currency", value.currency().getCurrencyCode());
        writer.writeEndDocument();
    }

    @Override
    public Money decode(BsonReader reader, DecoderContext decoderContext) {
        BigDecimal amount = null;
        String currency = null;
        reader.readStartDocument();
        while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
            String field = reader.readName();
            switch (field) {
                case "amount" -> amount = reader.readDecimal128().bigDecimalValue();
                case "currency" -> currency = reader.readString();
                default -> reader.skipValue();
            }
        }
        reader.readEndDocument();
        if (amount == null || currency == null) {
            throw new IllegalStateException("Corrupt Money BSON document: missing amount or currency");
        }
        return new Money(amount, Currency.getInstance(currency));
    }

    @Override
    public Class<Money> getEncoderClass() {
        return Money.class;
    }
}
