package com.kindergarten.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EmailVerificationServiceTest {
    @Test
    void sendsRegistrationCodeUsingResendHttpsApi() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailVerificationService service = resendService(builder, "test-api-key");

        server.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-api-key"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.from").value("Kindergarten <verified@example.com>"))
                .andExpect(jsonPath("$.to[0]").value("parent@example.com"))
                .andExpect(jsonPath("$.subject").value("Код подтверждения регистрации"))
                .andExpect(jsonPath("$.text").value(org.hamcrest.Matchers.containsString("Код действует 5 минут.")))
                .andRespond(withSuccess("{\"id\":\"email-id\"}", MediaType.APPLICATION_JSON));

        service.requestCode("parent@example.com");

        server.verify();
    }

    @Test
    void requiresResendCredentialsInsteadOfSilentlyFallingBackToSmtp() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailVerificationService service = resendService(builder, "");

        assertThatThrownBy(() -> service.requestCode("parent@example.com"))
                .isInstanceOfSatisfying(EmailVerificationService.EmailDeliveryException.class,
                        error -> assertThat(error.getMessage()).contains("RESEND_API_KEY"));

        server.verify();
    }

    private EmailVerificationService resendService(RestClient.Builder builder, String apiKey) {
        return new EmailVerificationService(
                "smtp.gmail.com", 587, "smtp-user", "smtp-password",
                "resend", apiKey, "Kindergarten <verified@example.com>", builder);
    }
}
