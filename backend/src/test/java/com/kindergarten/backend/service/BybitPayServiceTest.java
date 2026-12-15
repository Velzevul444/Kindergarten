package com.kindergarten.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kindergarten.backend.config.BybitPayProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class BybitPayServiceTest {
    JdbcTemplate jdbc;
    BybitPayClient client;
    BybitPayService service;
    UUID id;
    ObjectMapper mapper = new ObjectMapper();

    @BeforeEach void setup() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;MODE=PostgreSQL", "sa", ""));
        jdbc.execute("CREATE TABLE enrollment_payments (id UUID PRIMARY KEY, enrollment_id INT UNIQUE, idempotence_key VARCHAR(36), amount NUMERIC(20,8), currency VARCHAR(10), status VARCHAR(30), provider VARCHAR(20), provider_payment_id VARCHAR(100), confirmation_url TEXT, updated_at TIMESTAMP, qr_content TEXT)");
        jdbc.execute("CREATE SCHEMA kindergarten_backend");
        jdbc.execute("CREATE TABLE kindergarten_backend.enrollment (id UUID PRIMARY KEY, archived BOOLEAN NOT NULL DEFAULT FALSE)");
        jdbc.execute("""
                CREATE TABLE public.android_enrollment_payments (
                    id UUID PRIMARY KEY, enrollment_id UUID UNIQUE, idempotence_key VARCHAR(36),
                    amount NUMERIC(20,8), currency VARCHAR(10), status VARCHAR(30), provider VARCHAR(20),
                    provider_payment_id VARCHAR(100), confirmation_url TEXT, updated_at TIMESTAMP, qr_content TEXT)
                """);
        id = UUID.randomUUID();
        jdbc.update("INSERT INTO enrollment_payments VALUES (?, 1, 'trade123', 200, 'USDT', 'pending', 'bybit', '123', 'https://www.bybit.com/test', CURRENT_TIMESTAMP, NULL)", id);
        client = mock(BybitPayClient.class);
        service = new BybitPayService(jdbc, new BybitPayProperties("key", "secret", new BigDecimal("200"), "USDT", "https://example.com/", "merchant", "Shop", "8351", "https://example.com/api/payments/bybit/webhook", "public-key"), client);
    }

    void answer(String status, String amount, String currency, String trade) throws Exception {
        var order = mapper.createObjectNode().put("status", status).put("amount", amount)
                .put("currency", currency).put("merchantTradeNo", trade).put("payId", "123")
                .put("merchantId", "merchant").put("currencyType", "crypto").put("paymentType", "E_COMMERCE");
        when(client.query("trade123")).thenReturn(mapper.createObjectNode().set("order", order));
    }

    @Test void confirmsOnlyVerifiedPaymentAndDoesNotRegress() throws Exception {
        answer("PAY_SUCCESS", "200", "USDT", "trade123");
        assertThat(service.refreshPayment(id).status()).isEqualTo("succeeded");
        answer("PAY_PROCESS", "200", "USDT", "trade123");
        assertThat(service.refreshPayment(id).status()).isEqualTo("succeeded");
        answer("REFUND", "200", "USDT", "trade123");
        assertThat(service.refreshPayment(id).status()).isEqualTo("refunded");
    }

    @Test void rejectsAmountCurrencyAndOrderMismatch() throws Exception {
        for (String[] values : new String[][]{{"1","USDT","trade123"},{"200","BTC","trade123"},{"200","USDT","other"}}) {
            answer("PAY_SUCCESS", values[0], values[1], values[2]);
            assertThatThrownBy(() -> service.refreshPayment(id)).isInstanceOf(ResponseStatusException.class);
            assertThat(jdbc.queryForObject("SELECT status FROM enrollment_payments WHERE id = ?", String.class, id)).isEqualTo("pending");
        }
    }

    @Test void signatureMatchesKnownHmacVector() throws Exception {
        assertThat(BybitPayClient.sign("secret", "123", "key", "{}"))
            .isEqualTo("919692a2f76ebb32a9f14632f5407bed8c27ec1b6f27705db4d04fd29d9257e4");
    }

    @Test void rejectsUntrustedCheckoutAndQr() {
        assertThatThrownBy(() -> BybitPayService.validateCheckout("https://bybit.com.attacker.test/pay"))
            .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> BybitPayService.validQr("data:image/svg+xml;base64,abcd"))
            .isInstanceOf(ResponseStatusException.class);
        BybitPayService.validateCheckout("bybitapp://open/route?targetUrl=example");
    }

    @Test void doesNotReuseAnotherProvidersPayment() {
        jdbc.execute("CREATE TABLE enrollments (id INT PRIMARY KEY)");
        jdbc.update("INSERT INTO enrollments VALUES (1)");
        jdbc.update("UPDATE enrollment_payments SET provider = 'binance'");
        assertThatThrownBy(() -> service.startPayment(1, "device", "browser", "127.0.0.1"))
            .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(client);
    }

    @Test void creates200UsdtInvoiceAndReusesIt() throws Exception {
        jdbc.execute("CREATE TABLE enrollments (id INT PRIMARY KEY)");
        jdbc.update("INSERT INTO enrollments VALUES (2)");
        when(client.post(eq("/v5/bybitpay/create_pay"), anyMap())).thenAnswer(call -> {
            java.util.Map<String, Object> body = call.getArgument(1);
            assertThat(new BigDecimal(body.get("orderAmount").toString())).isEqualByComparingTo("200");
            assertThat(body.get("currency")).isEqualTo("USDT");
            var order = mapper.createObjectNode().put("merchantId", "merchant").put("paymentType", "E_COMMERCE")
                    .put("merchantTradeNo", body.get("merchantTradeNo").toString()).put("payId", "new123")
                    .put("currency", "USDT").put("currencyType", "crypto").put("amount", "200").put("status", "INIT");
            var result = mapper.createObjectNode().put("payId", "new123")
                    .put("checkoutLink", "bybitapp://open/route?targetUrl=example")
                    .put("qrContent", "data:image/png;base64,aGVsbG8=");
            result.set("order", order);
            when(client.query(body.get("merchantTradeNo").toString())).thenReturn(result);
            return result;
        });
        var first = service.startPayment(2, "device", "browser", "127.0.0.1");
        var second = service.startPayment(2, "device", "browser", "127.0.0.1");
        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.qrContent()).isEqualTo(first.qrContent());
        verify(client, times(1)).post(eq("/v5/bybitpay/create_pay"), anyMap());
    }

    @Test void createsAndReusesPaymentForAndroidEnrollment() throws Exception {
        UUID enrollmentId = UUID.randomUUID();
        jdbc.update("INSERT INTO kindergarten_backend.enrollment (id, archived) VALUES (?, FALSE)", enrollmentId);
        when(client.post(eq("/v5/bybitpay/create_pay"), anyMap())).thenAnswer(call -> {
            java.util.Map<String, Object> body = call.getArgument(1);
            var order = mapper.createObjectNode().put("merchantId", "merchant").put("paymentType", "E_COMMERCE")
                    .put("merchantTradeNo", body.get("merchantTradeNo").toString()).put("payId", "android123")
                    .put("currency", "USDT").put("currencyType", "crypto").put("amount", "200").put("status", "INIT");
            var result = mapper.createObjectNode().put("payId", "android123")
                    .put("checkoutLink", "https://www.bybit.com/pay/android")
                    .put("qrContent", "data:image/png;base64,aGVsbG8=");
            result.set("order", order);
            when(client.query(body.get("merchantTradeNo").toString())).thenReturn(result);
            return result;
        });

        var first = service.startAndroidPayment(enrollmentId, "android", "android", "127.0.0.1");
        var second = service.startAndroidPayment(enrollmentId, "android", "android", "127.0.0.1");

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(service.androidPayment(enrollmentId)).contains(second);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM public.android_enrollment_payments WHERE enrollment_id = ?",
                Integer.class, enrollmentId)).isEqualTo(1);
        verify(client, times(1)).post(eq("/v5/bybitpay/create_pay"), anyMap());
    }

    @Test void doesNotStartPaymentForArchivedAndroidEnrollment() {
        UUID enrollmentId = UUID.randomUUID();
        jdbc.update("INSERT INTO kindergarten_backend.enrollment (id, archived) VALUES (?, TRUE)", enrollmentId);

        assertThatThrownBy(() -> service.startAndroidPayment(enrollmentId, "android", "android", "127.0.0.1"))
                .isInstanceOf(com.kindergarten.backend.error.ResourceNotFoundException.class);
        verifyNoInteractions(client);
    }

    @Test void providerFailureLeavesPaymentPending() {
        when(client.query(anyString())).thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY));
        assertThatThrownBy(() -> service.refreshPayment(id)).isInstanceOf(ResponseStatusException.class);
        assertThat(jdbc.queryForObject("SELECT status FROM enrollment_payments WHERE id = ?", String.class, id)).isEqualTo("pending");
    }
}
