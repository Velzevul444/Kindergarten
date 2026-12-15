package com.kindergarten.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kindergarten.backend.config.BybitPayProperties;
import org.springframework.stereotype.Component;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.net.URLEncoder;
import java.util.HexFormat;
import java.util.Map;

@Component
public class BybitPayClient {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BybitPayClient.class);
    private static final String HOST = "https://api.bybit.com";
    private static final String RECV_WINDOW = "20000";
    private static final long CLOCK_SYNC_TTL_MS = 30_000;
    private final BybitPayProperties config;
    private final ObjectMapper mapper;
    private final RestClient client;
    private long clockOffsetMs;
    private long lastClockSyncAtMs;

    public BybitPayClient(BybitPayProperties config, ObjectMapper mapper, RestClient.Builder builder) {
        this.config = config;
        this.mapper = mapper;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        client = builder.requestFactory(factory).build();
    }

    public JsonNode post(String path, Map<String, Object> body) {
        try { return send(HttpMethod.POST, path, mapper.writeValueAsString(body)); }
        catch (Exception e) { throw unavailable(); }
    }
    public JsonNode query(String tradeNo) {
        String query = "merchantId=" + encode(config.merchantId()) + "&paymentType=E_COMMERCE&merchantTradeNo=" + encode(tradeNo);
        return send(HttpMethod.GET, "/v5/bybitpay/pay_result", query);
    }
    public Map<String, Object> checkConnection() {
        JsonNode result = send(HttpMethod.GET, "/v5/user/query-api", "", 0);
        boolean payPermission = false;
        for (JsonNode permission : result.path("permissions").path("FiatBitPay")) {
            if ("FaitPayOrder".equals(permission.asText())) payPermission = true;
        }
        return Map.of("connected", true, "retCode", 0,
                "endpoint", "GET https://api.bybit.com/v5/user/query-api",
                "readOnly", result.path("readOnly").asInt(1) == 1,
                "bybitPayPermission", payPermission,
                "checkedAt", java.time.Instant.now().toString(),
                "message", "Bybit подтвердил API-ключ. Это проверка связи, не оплата.");
    }
    // torch djl

    private JsonNode send(HttpMethod method, String path, String payload) {
        return send(method, path, payload, 100000);
    }

    private JsonNode send(HttpMethod method, String path, String payload, int successCode) {
        log.info("Bybit Pay API request method={} path={}", method, path);
        try {
            String timestamp = Long.toString(currentBybitTimestamp());
            var request = client.method(method).uri(URI.create(HOST + path + (method == HttpMethod.GET && !payload.isEmpty() ? "?" + payload : "")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-BAPI-API-KEY", config.apiKey()).header("X-BAPI-TIMESTAMP", timestamp)
                    .header("X-BAPI-RECV-WINDOW", RECV_WINDOW)
                    .header("X-BAPI-SIGN", sign(config.secretKey(), timestamp, config.apiKey(), payload));
            if (method == HttpMethod.POST) request.body(payload);
            JsonNode result = request.retrieve().body(JsonNode.class);
            int retCode = result == null ? -1 : result.path("retCode").asInt(-1);
            log.info("Bybit Pay API response method={} path={} retCode={}", method, path, retCode);
            if (result == null) throw unavailable();
            if (retCode != successCode) {
                log.warn("Bybit Pay API rejected request method={} path={} retCode={} retMsg={}",
                        method, path, retCode, result.path("retMsg").asText(""));
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Bybit Pay отклонил запрос (код " + retCode + ").");
            }
            if (!result.path("result").isObject()) throw unavailable();
            return result.path("result");
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            Throwable cause = e;
            while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
            log.warn("Bybit Pay API failed method={} path={} errorType={} causeType={} cause={}",
                    method, path, e.getClass().getSimpleName(),
                    cause.getClass().getSimpleName(), cause.getMessage());
            throw unavailable();
        }
    }

    private synchronized long currentBybitTimestamp() {
        long localNow = System.currentTimeMillis();
        if (lastClockSyncAtMs == 0 || localNow - lastClockSyncAtMs >= CLOCK_SYNC_TTL_MS) {
            long requestStartedAtMs = localNow;
            JsonNode response = client.get()
                    .uri(HOST + "/v5/market/time")
                    .retrieve()
                    .body(JsonNode.class);
            long responseReceivedAtMs = System.currentTimeMillis();
            long serverTimeMs = response == null ? 0 : response.path("time").asLong(0);
            if (response == null || response.path("retCode").asInt(-1) != 0 || serverTimeMs <= 0) {
                throw new IllegalStateException("Bybit не вернул корректное серверное время.");
            }
            clockOffsetMs = serverTimeMs - responseReceivedAtMs;
            lastClockSyncAtMs = responseReceivedAtMs;
            log.info("Bybit server clock synchronized offsetMs={} durationMs={}",
                    clockOffsetMs, responseReceivedAtMs - requestStartedAtMs);
        }
        return System.currentTimeMillis() + clockOffsetMs;
    }

    static String sign(String secret, String timestamp, String key, String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(
                (timestamp + key + RECV_WINDOW + payload).getBytes(StandardCharsets.UTF_8)));
    }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Bybit Pay не подтвердил запрос. Повторите проверку позже.");
    }
}
