package com.aegispay.sdk.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void normalizesScaleToCurrencyFractionDigits() {
        Money usd = Money.of("50", "USD");
        assertEquals(new BigDecimal("50.00"), usd.amount());

        Money jpy = Money.of("500", "JPY");
        assertEquals(new BigDecimal("500"), jpy.amount());
    }

    @Test
    void rejectsExcessPrecision() {
        assertThrows(IllegalArgumentException.class, () -> Money.of("10.123", "USD"));
        assertThrows(IllegalArgumentException.class, () -> Money.of("10.5", "JPY"));
    }

    @Test
    void supportsExactArithmeticWithinSameCurrency() {
        Money total = Money.of("50.00", "USD");
        Money fee = Money.of("1.50", "USD");
        Money net = total.subtract(fee);

        assertEquals(Money.of("48.50", "USD"), net);
        assertEquals(total, net.add(fee));
        assertTrue(net.isPositive());
        assertTrue(net.negate().isNegative());
    }

    @Test
    void rejectsCurrencyMismatch() {
        Money usd = Money.of("10.00", "USD");
        Money eur = Money.zero(Currency.getInstance("EUR"));
        assertThrows(IllegalArgumentException.class, () -> usd.add(eur));
        assertThrows(IllegalArgumentException.class, () -> usd.subtract(eur));
    }
}
