package com.kindergarten.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.kindergarten.backend.config.BybitPayProperties;
import com.kindergarten.backend.dto.BybitPaymentResponse;
import com.kindergarten.backend.error.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class BybitPayService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BybitPayService.class);
    private enum PaymentTable {
        WEB("public.enrollment_payments"),
        ANDROID("public.android_enrollment_payments");

        private final String name;

        PaymentTable(String name) {
            this.name = name;
        }
    }

    private final JdbcTemplate jdbc;
    private final BybitPayProperties config;
    private final BybitPayClient client;

    public BybitPayService(JdbcTemplate jdbc, BybitPayProperties config, BybitPayClient client) {
        this.jdbc = jdbc;
        this.config = config;
        this.client = client;
    }

    public BybitPaymentResponse startPayment(int enrollmentId, String device, String browser, String ip) {
        requireConfiguration();
        if (jdbc.queryForObject("SELECT COUNT(*) FROM public.enrollments WHERE id = ?", Integer.class, enrollmentId) == 0)
            throw new ResourceNotFoundException("Заявление не найдено");
        return startPayment(PaymentTable.WEB, enrollmentId, device, browser, ip);
    }

    public BybitPaymentResponse startAndroidPayment(UUID enrollmentId, String device, String browser, String ip) {
        requireConfiguration();
        if (jdbc.queryForObject("""
                SELECT COUNT(*) FROM kindergarten_backend.enrollment
                WHERE id = ? AND archived = FALSE
                """, Integer.class, enrollmentId) == 0)
            throw new ResourceNotFoundException("Активное заявление не найдено");
        return startPayment(PaymentTable.ANDROID, enrollmentId, device, browser, ip);
    }

    public Optional<BybitPaymentResponse> androidPayment(UUID enrollmentId) {
        return findOptional(PaymentTable.ANDROID, "enrollment_id", enrollmentId).map(this::response);
    }

    private BybitPaymentResponse startPayment(
            PaymentTable table, Object enrollmentId, String device, String browser, String ip) {
        // Commit the stable trade number BEFORE the network call: timeout/retry must never double-charge.
        jdbc.update("""
                INSERT INTO %s
                (id, enrollment_id, idempotence_key, amount, status, provider, currency)
                VALUES (?, ?, ?, ?, 'pending', 'bybit', ?)
                ON CONFLICT DO NOTHING
                """.formatted(table.name), UUID.randomUUID(), enrollmentId, UUID.randomUUID().toString().replace("-", ""),
                config.amount(), config.currency());
        Row row = find(table, "enrollment_id", enrollmentId);
        if (!"bybit".equals(row.provider()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "У заявления уже есть платёж другого провайдера");
        if (row.payId() != null || row.url() != null || !"pending".equals(row.status())) return refreshPayment(row.id());
        String returnUrl = config.returnUrl() + "?payment=" + row.id();
        JsonNode data;
        try {
            var body = new java.util.LinkedHashMap<String, Object>();
            body.put("merchantId", config.merchantId());
            body.put("paymentType", "E_COMMERCE");
            body.put("merchantTradeNo", row.tradeNo());
            body.put("orderAmount", row.amount().toPlainString());
            body.put("currency", row.currency());
            body.put("currencyType", "crypto");
            body.put("successUrl", returnUrl);
            body.put("failedUrl", returnUrl);
            body.put("webhookUrl", config.webhookUrl());
            body.put("env", Map.of("terminalType", "WEB", "device", device, "browserVersion", browser, "ip", ip));
            body.put("goods", List.of(Map.of("shoppingName", config.shopName(), "mccCode", config.mccCode(),
                    "goodsName", "Kindergarten enrollment " + enrollmentId)));
            data = client.post("/v5/bybitpay/create_pay", body);
        } catch (ResponseStatusException exception) {
            // A timeout or duplicate trade number may mean the order already exists.
            return refreshPayment(row.id());
        }
        verifyOrder(data.path("order"), row);
        String url = data.path("checkoutLink").asText();
        validateCheckout(url);
        String payId = data.path("payId").asText();
        if (payId.isBlank() || !payId.equals(data.path("order").path("payId").asText())) throw invalidResponse();
        jdbc.update("UPDATE " + table.name
                        + " SET provider_payment_id = ?, confirmation_url = ?, qr_content = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                payId, url, validQr(data.path("qrContent").asText()), row.id());
        log.info("Bybit Pay invoice created paymentId={}", row.id());
        return response(find(table, "id", row.id()));
    }

    public BybitPaymentResponse refreshPayment(UUID id) {
        requireConfiguration();
        Row row = findAny("id", id);
        if (!"bybit".equals(row.provider())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Другой провайдер платежа");
        JsonNode data = client.query(row.tradeNo()).path("order");
        verifyOrder(data, row);
        if (!row.tradeNo().equals(data.path("merchantTradeNo").asText())
                || data.path("payId").asText().isBlank()
                || (row.payId() != null && !row.payId().equals(data.path("payId").asText()))) throw invalidResponse();
        String status = switch (data.path("status").asText()) {
            case "PAY_SUCCESS" -> "succeeded";
            case "INIT", "PAY_PROCESS" -> "pending";
            case "CANCEL", "TIMEOUT", "PAY_FAILED" -> "canceled";
            case "PARTIAL_REFUND" -> "refunding";
            case "REFUND" -> "refunded";
            default -> throw invalidResponse();
        };
        // Late pending/cancel responses cannot overwrite a confirmed payment or refund.
        jdbc.update("""
                UPDATE %s SET status = ?, provider_payment_id = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND (status = 'pending' OR status = ? OR (status = 'succeeded' AND ? IN ('refunding','refunded'))
                OR (status = 'refunding' AND ? = 'refunded'))
                """.formatted(row.table().name), status, data.path("payId").asText(), id, status, status, status);
        Row verified = find(row.table(), "id", id);
        log.info("Bybit Pay payment verified paymentId={} status={}", id, verified.status());
        return response(verified);
    }

    private Row findAny(String column, Object value) {
        for (PaymentTable table : PaymentTable.values()) {
            Optional<Row> row = findOptional(table, column, value);
            if (row.isPresent()) return row.get();
        }
        throw new ResourceNotFoundException("Платёж не найден");
    }

    private Row find(PaymentTable table, String column, Object value) {
        return findOptional(table, column, value)
                .orElseThrow(() -> new ResourceNotFoundException("Платёж не найден"));
    }

    private Optional<Row> findOptional(PaymentTable table, String column, Object value) {
        return jdbc.query("SELECT * FROM " + table.name + " WHERE " + column + " = ?",
                (rs, n) -> new Row(rs.getObject("id", UUID.class), rs.getString("idempotence_key"),
                        rs.getBigDecimal("amount"), rs.getString("currency"), rs.getString("status"),
                        rs.getString("provider"), rs.getString("provider_payment_id"), rs.getString("confirmation_url"),
                        rs.getString("qr_content"), table), value).stream().findFirst();
    }

    private void verifyOrder(JsonNode data, Row row) {
        try {
            if (!config.merchantId().equals(data.path("merchantId").asText())
                    || !row.tradeNo().equals(data.path("merchantTradeNo").asText())
                    || !"E_COMMERCE".equals(data.path("paymentType").asText())
                    || !"crypto".equals(data.path("currencyType").asText())
                    || !row.currency().equals(data.path("currency").asText())
                    || row.amount().compareTo(new BigDecimal(data.path("amount").asText())) != 0) throw invalidResponse();
        } catch (NumberFormatException e) { throw invalidResponse(); }
    }

    private void requireConfiguration() {
        if (config.apiKey().isBlank() || config.secretKey().isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Настройте BYBIT_PAY_API_KEY и BYBIT_PAY_SECRET_KEY на сервере");
        if (config.merchantId().isBlank() || config.shopName().isBlank() || !config.mccCode().matches("[0-9]{4}")
                || config.webhookPublicKey().isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Настройте merchant ID, название магазина, MCC и публичный ключ webhook Bybit Pay");
        if (config.amount() == null || config.amount().signum() <= 0 || config.amount().scale() > 8
                || !config.currency().matches("[A-Z0-9]{2,10}"))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Настройте сумму BYBIT_PAY_AMOUNT и валюту BYBIT_PAY_CURRENCY");
        try {
            URI hook = URI.create(config.webhookUrl());
            if (!"https".equals(hook.getScheme()) || hook.getHost() == null) throw new IllegalArgumentException();
            URI uri = URI.create(config.returnUrl());
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getQuery() != null || uri.getFragment() != null)
                throw new IllegalArgumentException();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Настройте публичный HTTPS BYBIT_PAY_RETURN_URL без параметров");
        }
    }

    public void notified(String tradeNo) {
        Row row = findAny("idempotence_key", tradeNo);
        refreshPayment(row.id()); // Never trust callback status as proof of payment.
    }

    static void validateCheckout(String url) {
        try {
            URI uri = URI.create(url);
            boolean web = "https".equals(uri.getScheme()) && ("www.bybit.com".equals(uri.getHost()) || "bybit.com".equals(uri.getHost()));
            boolean app = "bybitapp".equals(uri.getScheme()) && "open".equals(uri.getHost()) && "/route".equals(uri.getPath());
            if ((!web && !app) || uri.getUserInfo() != null) throw new IllegalArgumentException();
        } catch (IllegalArgumentException e) { throw invalidResponse(); }
    }

    static String validQr(String qr) {
        if (qr.length() > 1000000 || !qr.matches("data:image/png;base64,[A-Za-z0-9+/=]+")) throw invalidResponse();
        return qr;
    }

    private static ResponseStatusException invalidResponse() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ответ Bybit Pay не прошёл проверку");
    }
    private BybitPaymentResponse response(Row row) {
        return new BybitPaymentResponse(row.id(), row.status(), row.amount(), row.url(), row.currency(), row.qr());
    }
    private record Row(UUID id, String tradeNo, BigDecimal amount, String currency, String status,
               String provider, String payId, String url, String qr, PaymentTable table) {}
}
