package com.kindergarten.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kindergarten.backend.config.BybitPayProperties;
import com.kindergarten.backend.service.BybitPayService;
import com.kindergarten.backend.service.BybitWebhookVerifier;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.Map;

@RestController
public class BybitWebhookController {
    private final BybitWebhookVerifier verifier;
    private final BybitPayService service;
    private final BybitPayProperties config;
    private final ObjectMapper mapper;
    public BybitWebhookController(BybitWebhookVerifier verifier, BybitPayService service, BybitPayProperties config, ObjectMapper mapper) {
        this.verifier = verifier; this.service = service; this.config = config; this.mapper = mapper;
    }
    @PostMapping("/api/payments/bybit/webhook")
    public Map<String, String> receive(@RequestHeader("timestamp") String timestamp,
            @RequestHeader("signature") String signature, @RequestBody String body) throws Exception {
        verifier.verify(timestamp, signature, body);
        var data = mapper.readTree(body);
        if (!"E_COMMERCE".equals(data.path("paymentType").asText())
                || !config.merchantId().equals(data.path("merchantId").asText()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Неизвестный тип уведомления или магазин");
        service.notified(data.path("merchantTradeNo").asText());
        return Map.of("retMsg", "success");
    }
}
