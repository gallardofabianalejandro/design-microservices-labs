package com.eshop.gateway.infrastructure;

import static com.eshop.gateway.support.GatewayTestSupport.call;
import static com.eshop.gateway.support.GatewayTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.gateway.support.FakeUpstream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayGraphqlBffDownIntegrationTest {

    private static final FakeUpstream BFF_DOWN = new FakeUpstream("bff");
    private static final String BFF_DOWN_URL = BFF_DOWN.url();
    private static final FakeUpstream CATALOG = new FakeUpstream("catalog");

    static {
        BFF_DOWN.close();
    }

    private final RestClient client;

    @Autowired
    GatewayGraphqlBffDownIntegrationTest(@LocalServerPort int port) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.bff-url", () -> BFF_DOWN_URL);
        registry.add("app.gateway.catalog-url", CATALOG::url);
    }

    @AfterAll
    static void stop() {
        CATALOG.close();
    }

    @Test
    void graphql_whenBffIsDown_thenServiceUnavailableAndOtherRoutesKeepWorking() {
        var token = validToken("ana");

        var response = call(client, HttpMethod.POST, "/graphql", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("bff-service");
        assertThat(response.getHeaders().getFirst("X-Request-Id")).isNotBlank();
        assertThat(response.getBody()).contains("UPSTREAM_UNAVAILABLE");
        assertThat(call(client, HttpMethod.GET, "/api/v1/products", token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
