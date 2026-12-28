package com.aegispay.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.aegispay.contract.events.v1.PaymentEventType;
import com.aegispay.contract.events.v1.PaymentEventV1;
import com.aegispay.contract.payment.v1.model.CreatePaymentRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.ByteArrayOutputStream;
import org.apache.avro.io.BinaryDecoder;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificDatumWriter;
import org.apache.avro.util.ClassSecurityValidator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ContractModelsTest {

    @BeforeAll
    static void trustContractEventPackage() {
        ClassSecurityValidator.setGlobal(ClassSecurityValidator.composite(
                ClassSecurityValidator.DEFAULT,
                clazz -> clazz.getPackageName().startsWith("com.aegispay.contract.events")));
    }

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void toleratesUnknownFutureFieldsInOpenApiDto() throws Exception {
        String futureJson = """
                {
                  "amount": { "amount": "50.00", "currency": "USD" },
                  "customerId": "cust-123",
                  "paymentMethodToken": "tok_visa_4242",
                  "futureOptionalFieldV2": "ignored-safely"
                }
                """;
        CreatePaymentRequest req = mapper.readValue(futureJson, CreatePaymentRequest.class);
        assertEquals("50.00", req.getAmount().getAmount());
        assertEquals("USD", req.getAmount().getCurrency());
        assertEquals("cust-123", req.getCustomerId());
    }

    @Test
    void roundTripsAvroPaymentEventWithExactDecimalString() throws Exception {
        PaymentEventV1 event = PaymentEventV1.newBuilder()
                .setEventId("evt-1")
                .setEventType(PaymentEventType.AUTHORIZED)
                .setOccurredAtEpochMs(1_700_000_000_000L)
                .setTenantId("merchant-01")
                .setCorrelationId("corr-1")
                .setPaymentId("pay-1")
                .setCustomerId("cust-1")
                .setAmountDecimal("48.50")
                .setCurrency("USD")
                .build();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new SpecificDatumWriter<>(PaymentEventV1.class).write(event, encoder);
        encoder.flush();

        BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(out.toByteArray(), null);
        PaymentEventV1 decoded = new SpecificDatumReader<>(PaymentEventV1.class).read(null, decoder);

        assertEquals("48.50", decoded.getAmountDecimal());
        assertEquals(1, decoded.getSchemaVersion());
        assertEquals(PaymentEventType.AUTHORIZED, decoded.getEventType());
        assertNull(decoded.getRiskScore());
    }
}
