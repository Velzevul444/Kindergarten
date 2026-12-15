package com.kindergarten.backend.service;

import com.kindergarten.backend.config.BybitPayProperties;
import org.junit.jupiter.api.Test;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import static org.assertj.core.api.Assertions.*;

class BybitWebhookVerifierTest {
    @Test void acceptsAuthenticBodyAndRejectsTamperingAndStaleTimestamp() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        var config = new BybitPayProperties("", "", null, "", "", "", "", "", "",
                Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
        var verifier = new BybitWebhookVerifier(config);
        String timestamp = Long.toString(Instant.now().getEpochSecond());
        String body = "{\"status\":\"PAY_SUCCESS\"}";
        var signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(pair.getPrivate());
        signer.update((timestamp + body).getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getEncoder().encodeToString(signer.sign());
        verifier.verify(timestamp, signature, body);
        assertThatThrownBy(() -> verifier.verify(timestamp, signature, body + " ")).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThatThrownBy(() -> verifier.verify("1", signature, body)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
}
