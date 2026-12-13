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
        properties = {
            "app.gateway.resilience.timeout=1s",
            "app.gateway.resilience.minimum-calls=3",
            "app.gateway.resilience.sliding-window-size=4",
            "app.gateway.resilience.wait-in-open-state=30s"
        })
@ActiveProfiles("test")
class GatewayResilienceIntegrationTest {

    private static final FakeUpstream BASKET = new FakeUpstream("basket");
    private static final FakeUpstream ORDERING = new FakeUpstream("ordering");
    private static final FakeUpstream CATALOG_DOWN = new FakeUpstream("catalog");
    private static final String CATALOG_DOWN_URL = CATALOG_DOWN.url();

    static {
        CATALOG_DOWN.close();
    }

    private final RestClient client;

    @Autowired
    GatewayResilienceIntegrationTest(@LocalServerPort int port) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.catalog-url", () -> CATALOG_DOWN_URL);
        registry.add("app.gateway.basket-url", BASKET::url);
        registry.add("app.gateway.ordering-url", ORDERING::url);
    }

    @AfterAll
    static void stop() {
        BASKET.close();
        ORDERING.close();
    }

    @BeforeEach
    void reset() {
        BASKET.clear();
        ORDERING.clear();
    }

    @Test
    void products_whenCatalogIsDown_thenServiceUnavailableProblemWithFallbackAndOtherRoutesKeepWorking() {
        var token = validToken("ana");

        var response = call(client, HttpMethod.GET, "/api/v1/products", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getHeaders().getFirst("Retry-After")).isNotBlank();
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("catalog-service");
        assertThat(response.getBody()).contains("UPSTREAM_UNAVAILABLE");

        assertThat(call(client, HttpMethod.GET, "/api/v1/cart", token).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(client, HttpMethod.GET, "/api/v1/orders/1", token).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void products_whenCatalogKeepsFailing_thenCircuitOpensAndKeepsAnsweringFallback() {
        var token = validToken("ana");

        for (int i = 0; i < 6; i++) {
            var response = call(client, HttpMethod.GET, "/api/v1/products", token);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(response.getBody()).contains("UPSTREAM_UNAVAILABLE");
        }
    }

    @Test
    void cart_whenBasketIsSlowerThanTimeout_thenFallbackIsServed() {
        BASKET.delayingMillis(3000);

        var response = call(client, HttpMethod.GET, "/api/v1/cart", validToken("ana"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getFirst("X-Upstream")).isEqualTo("basket-service");
        assertThat(call(client, HttpMethod.GET, "/api/v1/orders/1", validToken("ana")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void cart_whenUpstreamKeepsAnswering503_thenPassedThroughAndCircuitDoesNotOpen() {
        var token = validToken("ana");
        BASKET.respondingWith(503).withResponseHeader("Retry-After", "7");

        for (int i = 0; i < 8; i++) {
            var response = call(client, HttpMethod.GET, "/api/v1/cart", token);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(response.getBody()).isEqualTo("{\"service\":\"basket\"}");
            assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("7");
        }

        BASKET.clear();
        assertThat(call(client, HttpMethod.GET, "/api/v1/cart", token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
