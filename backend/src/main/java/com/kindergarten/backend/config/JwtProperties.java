package com.kindergarten.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {
    private String secretBase64;
    private String issuer;
    private int accessMinutes = 15;
    private int refreshDays = 14;

    public String getSecretBase64() { return secretBase64; }
    public void setSecretBase64(String secretBase64) { this.secretBase64 = secretBase64; }
    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }
    public int getAccessMinutes() { return accessMinutes; }
    public void setAccessMinutes(int accessMinutes) { this.accessMinutes = accessMinutes; }
    public int getRefreshDays() { return refreshDays; }
    public void setRefreshDays(int refreshDays) { this.refreshDays = refreshDays; }
}
