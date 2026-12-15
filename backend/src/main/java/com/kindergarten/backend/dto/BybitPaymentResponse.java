package com.kindergarten.backend.dto;
import java.math.BigDecimal;
import java.util.UUID;
public record BybitPaymentResponse(UUID id, String status, BigDecimal amount, String confirmationUrl, String currency, String qrContent) {}
