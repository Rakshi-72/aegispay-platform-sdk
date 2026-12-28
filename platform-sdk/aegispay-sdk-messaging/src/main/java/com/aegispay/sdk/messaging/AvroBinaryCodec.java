package com.aegispay.sdk.messaging;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Objects;
import org.apache.avro.io.BinaryDecoder;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificDatumWriter;
import org.apache.avro.specific.SpecificRecord;
import org.apache.avro.util.ClassSecurityValidator;

/**
 * Shared Avro binary encoder/decoder explicitly scoping trusted contract packages per Avro ClassSecurityValidator.
 */
public final class AvroBinaryCodec {
    static {
        ClassSecurityValidator.setGlobal(ClassSecurityValidator.composite(
                ClassSecurityValidator.DEFAULT,
                clazz -> clazz.getPackageName().startsWith("com.aegispay.contract.events")));
    }

    private AvroBinaryCodec() {}

    public static <T extends SpecificRecord> byte[] encode(T record, Class<T> type) {
        Objects.requireNonNull(record, "record must not be null");
        Objects.requireNonNull(type, "type must not be null");
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(outputStream, null);
            new SpecificDatumWriter<>(type).write(record, encoder);
            encoder.flush();
            return outputStream.toByteArray();
        } catch (IOException ioException) {
            throw new IllegalStateException("Failed to encode Avro " + type.getSimpleName(), ioException);
        }
    }

    public static <T extends SpecificRecord> T decode(byte[] bytes, Class<T> type) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        Objects.requireNonNull(type, "type must not be null");
        try {
            BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(bytes, null);
            return new SpecificDatumReader<>(type).read(null, decoder);
        } catch (IOException ioException) {
            throw new IllegalStateException("Failed to decode Avro " + type.getSimpleName(), ioException);
        }
    }
}
