package com.eshop.ordering.infrastructure.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.ordering.infrastructure.serviceauth.ServiceAuthProperties;
import com.eshop.ordering.infrastructure.serviceauth.ServiceTokenInterceptor;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import com.eshop.ordering.domain.exception.PaymentDeclinedException;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/** El adaptador contra un payment-service simulado por HTTP: 402 es rechazo de negocio, el resto es transitorio. */
class PaymentHttpAdapterTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";

    private HttpServer server;
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private volatile int status = 200;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/payments", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " key="
                    + exchange.getRequestHeaders().getFirst("Idempotency-Key") + " auth="
                    + (exchange.getRequestHeaders().getFirst("Authorization") != null));
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private RestClient client() {
        var props = new ServiceAuthProperties(SECRET, "ecosystem", "eshop-api", "ordering-service", Duration.ofSeconds(60));
        return RestClient.builder().baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .requestInterceptor(new ServiceTokenInterceptor(props, Clock.systemUTC())).build();
    }

    private PaymentHttpAdapter adapter() {
        var api = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client())).build().createClient(PaymentApi.class);
        return new PaymentHttpAdapter(api);
    }

    @Test
    void chargeRefundCapture_whenOk_thenCallsTheRightPathsWithKeyAndServiceToken() {
        var id = UUID.randomUUID();
        status = 201;

        adapter().charge(id, new BigDecimal("39.98"), "USD", "tok_visa", "saga:charge");
        adapter().refund(id);
        adapter().capture(id);

        assertThat(requests).containsExactly("POST /api/v1/payments key=saga:charge auth=true",
                "POST /api/v1/payments/" + id + "/refund key=null auth=true",
                "POST /api/v1/payments/" + id + "/capture key=null auth=true");
    }

    @Test
    void charge_whenPaymentRequired_thenDeclined() {
        status = 402;

        assertThatThrownBy(() -> adapter().charge(UUID.randomUUID(), BigDecimal.ONE, "USD", "tok_declined", "k"))
                .isInstanceOf(PaymentDeclinedException.class);
    }

    @Test
    void charge_whenServerError_thenTheHttpErrorIsPropagatedAsTransient() {
        status = 500;

        assertThatThrownBy(() -> adapter().charge(UUID.randomUUID(), BigDecimal.ONE, "USD", "tok_visa", "k"))
                .isInstanceOf(RestClientResponseException.class);
    }
}
