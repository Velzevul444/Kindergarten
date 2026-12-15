package ru.mirea.kindergarten.android.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class PaymentLinkTest {
    @Test
    public void allowsOnlyBybitWebAndAppLinks() {
        assertEquals("https://www.bybit.com/pay/123",
                PaymentLink.validate("https://www.bybit.com/pay/123").toString());
        assertEquals("bybitapp://open/route?targetUrl=example",
                PaymentLink.validate("bybitapp://open/route?targetUrl=example").toString());
    }

    @Test
    public void rejectsUntrustedHostsSchemesAndCredentials() {
        for (String value : new String[]{
                "https://bybit.com.attacker.test/pay",
                "http://bybit.com/pay",
                "https://name:password@bybit.com/pay",
                "bybitapp://open/other"
        }) {
            assertThrows(IllegalArgumentException.class, () -> PaymentLink.validate(value));
        }
    }
}
