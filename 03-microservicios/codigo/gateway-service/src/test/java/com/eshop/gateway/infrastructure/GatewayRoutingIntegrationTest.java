package com.eshop.gateway.infrastructure;

import static com.eshop.gateway.support.GatewayTestSupport.SECRET;
import static com.eshop.gateway.support.GatewayTestSupport.call;
import static com.eshop.gateway.support.GatewayTestSupport.token;
import static com.eshop.gateway.support.GatewayTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.gateway.support.FakeUpstream;
import java.time.Instant;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayRoutingIntegrationTest {

    private static final FakeUpstream CATALOG = new FakeUpstream("catalog");
    private static final FakeUpstream BASKET = new FakeUpstream("basket");
    private static final FakeUpstream ORDERING = new FakeUpstream("ordering");
    private static final FakeUpstream IDENTITY = new FakeUpstream("identity");

    private final RestClient client;

    @Autowired
    GatewayRoutingIntegrationTest(@LocalServerPort int port) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.catalog-url", CATALOG::url);
        registry.add("app.gateway.basket-url", BASKET::url);
        registry.add("app.gateway.ordering-url", ORDERING::url);
        registry.add("app.gateway.identity-url", IDENTITY::url);
    }

    @AfterAll
    static void stop() {
        CATALOG.close();
        BASKET.close();
        ORDERING.close();
        IDENTITY.close();
    }

    @BeforeEach
    void reset() {
        CATALOG.clear();
        BASKET.clear();
        ORDERING.clear();
        IDENTITY.clear();
    }

    @Test
    void products_whenValidToken_thenProxiedToCatalogWithPathQueryAndAuthorizationIntact() {
        var token = validToken("ana");

        var response = call(client, HttpMethod.GET, "/api/v1/products/42?expand=brand", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("catalog");
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("catalog-service");
        assertThat(CATALOG.last().uri()).isEqualTo("/api/v1/products/42?expand=brand");
        assertThat(CATALOG.last().headers()).containsEntry("authorization", "Bearer " + token);
    }

    @Test
    void cart_whenValidToken_thenProxiedToBasket() {
        var response = call(client, HttpMethod.GET, "/api/v1/cart", validToken("ana"));

        assertThat(response.getBody()).contains("basket");
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("basket-service");
        assertThat(BASKET.last().uri()).isEqualTo("/api/v1/cart");
    }

    @Test
    void orders_whenValidToken_thenProxiedToOrdering() {
        var response = call(client, HttpMethod.GET, "/api/v1/orders/7", validToken("ana"));

        assertThat(response.getBody()).contains("ordering");
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("ordering-service");
        assertThat(ORDERING.last().uri()).isEqualTo("/api/v1/orders/7");
    }

    @Test
    void checkout_whenPostOrders_thenProxiedToOrderingWithBody() {
        var response = client.post().uri("/api/v1/orders")
                .header("Authorization", "Bearer " + validToken("ana"))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"basketId\":\"1\"}")
                .retrieve().onStatus(status -> true, (req, res) -> { }).toEntity(String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ORDERING.last().method()).isEqualTo("POST");
    }

    @Test
    void authAndWellKnown_whenNoToken_thenProxiedToIdentity() {
        var login = call(client, HttpMethod.POST, "/api/auth/login", null);
        var jwks = call(client, HttpMethod.GET, "/.well-known/jwks.json", null);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(jwks.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(login.getHeaders().getFirst("X-Upstream")).isEqualTo("identity");
        assertThat(IDENTITY.received()).extracting(FakeUpstream.Received::uri)
                .containsExactly("/api/auth/login", "/.well-known/jwks.json");
    }

    @Test
    void health_whenNoToken_thenPublic() {
        var response = call(client, HttpMethod.GET, "/actuator/health/liveness", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void apiV1_whenNoTokenExpiredOrForeignSecret_thenUnauthorizedProblemJsonAndNothingReachesUpstream() {
        var expired = token(SECRET, Instant.now().minusSeconds(60), "ana");
        var foreign = token("otro-secreto-otro-secreto-otro-secreto-123", Instant.now().plusSeconds(600), "ana");

        for (String bearer : new String[] {null, expired, foreign}) {
            var response = call(client, HttpMethod.GET, "/api/v1/products", bearer);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(response.getBody()).contains("\"status\":401");
        }
        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void request_whenNoRequestId_thenGeneratedAndSentUpstreamAndReturned() {
        var response = call(client, HttpMethod.GET, "/api/v1/products", validToken("ana"));

        var returned = response.getHeaders().getFirst("X-Request-Id");
        assertThat(returned).isNotBlank();
        assertThat(CATALOG.last().headers()).containsEntry("x-request-id", returned);
    }

    @Test
    void request_whenRequestIdAndTraceparent_thenPropagatedUnchanged() {
        var traceparent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";

        var response = client.get().uri("/api/v1/products")
                .header("Authorization", "Bearer " + validToken("ana"))
                .header("X-Request-Id", "req-123")
                .header("traceparent", traceparent)
                .retrieve().toEntity(String.class);

        assertThat(response.getHeaders().getFirst("X-Request-Id")).isEqualTo("req-123");
        assertThat(CATALOG.last().headers()).containsEntry("x-request-id", "req-123");
        assertThat(CATALOG.last().headers().get("traceparent")).contains("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    void request_whenRequestIdIsMalformed_thenReplacedByGeneratedOne() {
        var response = client.get().uri("/api/v1/products")
                .header("Authorization", "Bearer " + validToken("ana"))
                .header("X-Request-Id", "bad id;with spaces")
                .retrieve().toEntity(String.class);

        assertThat(response.getHeaders().getFirst("X-Request-Id")).doesNotContain(" ").isNotEqualTo("bad id;with spaces");
    }

    @Test
    void upstreamError_whenUpstreamAnswers500_thenPassedThroughUntouched() {
        CATALOG.respondingWith(500);

        var response = call(client, HttpMethod.GET, "/api/v1/products", validToken("ana"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).contains("catalog");
    }

    @Test
    void publicRoutes_whenExpiredBearerSent_thenIgnoredAndForwardedToUpstream() {
        var expired = token(SECRET, Instant.now().minusSeconds(60), "ana");

        var login = call(client, HttpMethod.POST, "/api/auth/login", expired);
        var jwks = call(client, HttpMethod.GET, "/.well-known/jwks.json", "basura");
        var health = call(client, HttpMethod.GET, "/actuator/health/liveness", expired);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(jwks.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(IDENTITY.received().get(0).headers()).containsEntry("authorization", "Bearer " + expired);
    }

    @Test
    void request_whenUpstreamReturnsItsOwnRequestId_thenResponseHasExactlyOneValue() {
        CATALOG.withResponseHeader("X-Request-Id", "mi-id-123");

        var response = client.get().uri("/api/v1/products")
                .header("Authorization", "Bearer " + validToken("ana"))
                .header("X-Request-Id", "mi-id-123")
                .retrieve().toEntity(String.class);

        assertThat(response.getHeaders().get("X-Request-Id")).containsExactly("mi-id-123");
    }
}
