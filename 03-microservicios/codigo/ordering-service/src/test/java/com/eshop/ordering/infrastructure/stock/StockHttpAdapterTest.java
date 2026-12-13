package com.eshop.ordering.infrastructure.stock;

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
import com.eshop.ordering.domain.exception.OutOfStockException;
import com.eshop.ordering.domain.model.StockLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/** El adaptador contra un stock-service simulado por HTTP: 409 es negocio, el resto es transitorio, siempre con token de servicio. */
class StockHttpAdapterTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";

    private HttpServer server;
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private volatile int status = 200;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/reservations", exchange -> {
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

    private StockHttpAdapter adapter() {
        var api = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client())).build().createClient(StockApi.class);
        return new StockHttpAdapter(api);
    }

    @Test
    void reserveReleaseCommit_whenOk_thenCallsTheRightPathsWithKeyAndServiceToken() {
        var id = UUID.randomUUID();
        status = 201;

        adapter().reserve(id, List.of(new StockLine(1, 2)), "saga:reserve");
        adapter().release(id);
        adapter().commit(id);

        assertThat(requests).containsExactly("POST /api/v1/reservations key=saga:reserve auth=true",
                "POST /api/v1/reservations/" + id + "/release key=null auth=true",
                "POST /api/v1/reservations/" + id + "/commit key=null auth=true");
    }

    @Test
    void reserve_whenConflict_thenOutOfStock() {
        status = 409;

        assertThatThrownBy(() -> adapter().reserve(UUID.randomUUID(), List.of(new StockLine(1, 2)), "k"))
                .isInstanceOf(OutOfStockException.class);
    }

    @Test
    void reserve_whenServerError_thenTheHttpErrorIsPropagatedAsTransient() {
        status = 503;

        assertThatThrownBy(() -> adapter().reserve(UUID.randomUUID(), List.of(new StockLine(1, 2)), "k"))
                .isInstanceOf(RestClientResponseException.class);
    }
}
