package com.eshop.gateway.infrastructure;

import static com.eshop.gateway.support.GatewayTestSupport.call;
import static com.eshop.gateway.support.GatewayTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.gateway.support.FakeUpstream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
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

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.gateway.checkout-rate-limit.capacity=2"})
@ActiveProfiles("test")
class GatewayGraphqlIntegrationTest {

    private static final FakeUpstream BFF = new FakeUpstream("bff");
    private static final FakeUpstream CATALOG = new FakeUpstream("catalog");
    private final RestClient client;

    @Autowired
    GatewayGraphqlIntegrationTest(@LocalServerPort int port) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.bff-url", BFF::url);
        registry.add("app.gateway.catalog-url", CATALOG::url);
    }

    @AfterAll
    static void stop() {
        BFF.close();
        CATALOG.close();
    }

    @BeforeEach
    void reset() {
        BFF.clear();
        CATALOG.clear();
    }

    @Test
    void graphql_whenValidToken_thenProxiedToBffWithBodyAndAuthorization() {
        var token = validToken("ana");
        var query = "{\"query\":\"{ products { id } }\"}";

        var response = client.post().uri("/graphql")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(query)
                .retrieve().onStatus(status -> true, (req, res) -> { }).toEntity(String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("bff-service");
        assertThat(response.getHeaders().getFirst("X-Request-Id")).isNotBlank();
        assertThat(BFF.last().method()).isEqualTo("POST");
        assertThat(BFF.last().uri()).isEqualTo("/graphql");
        assertThat(BFF.last().body()).isEqualTo(query);
        assertThat(BFF.last().headers()).containsEntry("authorization", "Bearer " + token);
    }

    @Test
    void orderDetail_whenValidToken_thenGoesToBffAndNotToOrdering() {
        var token = validToken("ana");

        var response = call(client, HttpMethod.GET, "/api/v1/orders/0b0e6c1e-5f6e-4a43-9a3e-1c1f3f0b9a11/detail", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("bff-service");
        assertThat(BFF.last().uri()).isEqualTo("/api/v1/orders/0b0e6c1e-5f6e-4a43-9a3e-1c1f3f0b9a11/detail");
        assertThat(BFF.last().headers()).containsEntry("authorization", "Bearer " + token);
    }

    @Test
    void orderDetail_whenNoToken_thenUnauthorizedAndNothingReachesBff() {
        var response = call(client, HttpMethod.GET, "/api/v1/orders/0b0e6c1e-5f6e-4a43-9a3e-1c1f3f0b9a11/detail", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(BFF.received()).isEmpty();
    }

    @Test
    void graphql_whenGet_thenProxiedToBff() {
        var response = call(client, HttpMethod.GET, "/graphql?query=products", validToken("ana"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(BFF.last().uri()).isEqualTo("/graphql?query=products");
    }

    @Test
    void graphql_whenNoToken_thenUnauthorizedAndNothingReachesBff() {
        var response = call(client, HttpMethod.POST, "/graphql", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(BFF.received()).isEmpty();
    }

    @Test
    void graphiql_whenRequested_thenNotExposed() {
        var response = call(client, HttpMethod.GET, "/graphiql", validToken("ana"));

        assertThat(response.getStatusCode().is4xxClientError()).isTrue();
        assertThat(BFF.received()).isEmpty();
    }

    @Test
    void graphql_whenManyRequestsFromSameUser_thenNoRateLimit() {
        var token = validToken("ana");

        for (int i = 0; i < 5; i++) {
            assertThat(call(client, HttpMethod.POST, "/graphql", token).getStatusCode()).isEqualTo(HttpStatus.OK);
        }
    }
}
