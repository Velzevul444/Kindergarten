package com.kindergarten.backend.config;
import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
@ConfigurationProperties(prefix = "app.bybit-pay")
public record BybitPayProperties(String apiKey, String secretKey, BigDecimal amount, String currency,
        String returnUrl, String merchantId, String shopName, String mccCode, String webhookUrl, String webhookPublicKey) {}
