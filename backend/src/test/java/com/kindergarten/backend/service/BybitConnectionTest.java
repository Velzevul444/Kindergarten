package com.kindergarten.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kindergarten.backend.config.BybitPayProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class BybitConnectionTest {
    @Test void checkIsReadOnlyAndDoesNotExposeProviderSecrets() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var client = new BybitPayClient(new BybitPayProperties("key", "secret", new BigDecimal("200"), "USDT", "", "", "", "", "", ""), new ObjectMapper(), RestClient.builder());
        ReflectionTestUtils.setField(client, "client", builder.build());
        server.expect(requestTo("https://api.bybit.com/v5/market/time"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("""
                    {"retCode":0,"result":{"timeSecond":"1700000000","timeNano":"1700000000000000000"},
                     "time":1700000000000}
                    """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.bybit.com/v5/user/query-api"))
            .andExpect(method(HttpMethod.GET)).andExpect(header("X-BAPI-API-KEY", "key"))
            .andExpect(header("X-BAPI-RECV-WINDOW", "20000"))
            .andExpect(request -> {
                long timestamp = Long.parseLong(request.getHeaders().getFirst("X-BAPI-TIMESTAMP"));
                assertThat(timestamp).isBetween(1_700_000_000_000L, 1_700_000_001_000L);
            })
            .andRespond(withSuccess("{\"retCode\":0,\"result\":{\"apiKey\":\"sensitive\",\"userID\":123,\"readOnly\":0,\"permissions\":{\"FiatBitPay\":[\"FaitPayOrder\"]}}}", MediaType.APPLICATION_JSON));
        var result = client.checkConnection();
        assertThat(result).containsEntry("connected", true).containsEntry("retCode", 0)
            .containsEntry("readOnly", false).containsEntry("bybitPayPermission", true);
        assertThat(result.toString()).doesNotContain("sensitive", "userID", "apiKey", "secret");
        server.verify();
        server.reset();
        server.expect(requestTo("https://api.bybit.com/v5/user/query-api"))
            .andRespond(withSuccess("{\"retCode\":10002,\"result\":{}}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(client::checkConnection)
            .isInstanceOfSatisfying(ResponseStatusException.class,
                    error -> assertThat(error.getReason()).contains("10002"));
        server.verify();
    }
}
