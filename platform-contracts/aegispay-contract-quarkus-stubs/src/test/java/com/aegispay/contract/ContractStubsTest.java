package com.aegispay.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aegispay.contract.ledger.v1.api.LedgerApi;
import com.aegispay.contract.payment.v1.api.PaymentsApi;
import com.aegispay.contract.risk.admin.v1.api.RiskRulesApi;
import com.aegispay.contract.risk.v1.DecimalMoney;
import com.aegispay.contract.risk.v1.RiskDecision;
import com.aegispay.contract.risk.v1.ScorePaymentRequest;
import com.aegispay.contract.risk.v1.ScorePaymentResponse;
import org.junit.jupiter.api.Test;

class ContractStubsTest {

    @Test
    void generatesJakartaRestInterfaces() {
        assertTrue(PaymentsApi.class.isInterface());
        assertTrue(LedgerApi.class.isInterface());
        assertTrue(RiskRulesApi.class.isInterface());
    }

    @Test
    void generatesGrpcProtobufMessagesWithExactDecimalMoney() {
        ScorePaymentRequest req = ScorePaymentRequest.newBuilder()
                .setTenantId("merchant-01")
                .setPaymentId("pay-1")
                .setCustomerId("cust-1")
                .setAmount(DecimalMoney.newBuilder().setAmount("50.00").setCurrency("USD").build())
                .setCountryCode("US")
                .setVelocityKey("cust-1:card-hash")
                .setCorrelationId("corr-1")
                .build();

        ScorePaymentResponse resp = ScorePaymentResponse.newBuilder()
                .setDecision(RiskDecision.RISK_DECISION_ALLOW)
                .setScore(18)
                .setRuleSetVersion("v1")
                .build();

        assertEquals("50.00", req.getAmount().getAmount());
        assertEquals(RiskDecision.RISK_DECISION_ALLOW, resp.getDecision());
    }
}
