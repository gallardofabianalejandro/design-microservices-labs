package com.eshop.gateway.infrastructure;

import static com.eshop.gateway.support.GatewayTestSupport.call;
import static com.eshop.gateway.support.GatewayTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eshop.gateway.support.FakeUpstream;
import java.time.Duration;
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

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.gateway.checkout-rate-limit.capacity=3", "app.gateway.checkout-rate-limit.period=2s"})
@ActiveProfiles("test")
class GatewayRateLimitIntegrationTest {

    private static final FakeUpstream ORDERING = new FakeUpstream("ordering");
    private static final FakeUpstream CATALOG = new FakeUpstream("catalog");

    private final RestClient client;

    @Autowired
    GatewayRateLimitIntegrationTest(@LocalServerPort int port) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.ordering-url", ORDERING::url);
        registry.add("app.gateway.catalog-url", CATALOG::url);
    }

    @AfterAll
    static void stop() {
        ORDERING.close();
        CATALOG.close();
    }

    @Test
    void checkout_whenCapacityExceeded_thenTooManyRequestsWithRetryAfterOnlyForThatUser() {
        var ana = validToken("ana");
        for (int i = 0; i < 3; i++) {
            assertThat(call(client, HttpMethod.POST, "/api/v1/orders", ana).getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        var limited = call(client, HttpMethod.POST, "/api/v1/orders", ana);

        assertThat(limited.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(limited.getHeaders().getFirst("Retry-After")).isNotBlank();
        assertThat(limited.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(ORDERING.received()).hasSize(3);

        assertThat(call(client, HttpMethod.POST, "/api/v1/orders", validToken("beto")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(call(client, HttpMethod.GET, "/api/v1/orders/1", ana).getStatusCode()).isEqualTo(HttpStatus.OK);
        for (int i = 0; i < 5; i++) {
            assertThat(call(client, HttpMethod.GET, "/api/v1/products", ana).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }
    }

    @Test
    void checkout_whenPeriodElapses_thenUserCanCheckoutAgain() {
        var carla = validToken("carla");
        for (int i = 0; i < 3; i++) {
            call(client, HttpMethod.POST, "/api/v1/orders", carla);
        }
        assertThat(call(client, HttpMethod.POST, "/api/v1/orders", carla).getStatusCode())
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(call(client, HttpMethod.POST, "/api/v1/orders", carla).getStatusCode())
                        .isEqualTo(HttpStatus.OK));
    }
}
