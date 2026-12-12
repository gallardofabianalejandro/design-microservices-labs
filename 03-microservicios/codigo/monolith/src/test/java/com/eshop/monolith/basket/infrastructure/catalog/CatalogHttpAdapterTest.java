package com.eshop.monolith.basket.infrastructure.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.basket.domain.exception.CatalogUnavailableException;
import com.eshop.monolith.basket.domain.exception.ProductNotFoundException;
import com.eshop.monolith.basket.domain.port.out.ProductCatalog;
import com.nacionservicios.emv.httpclient.autoconfigure.HttpClientAutoConfiguration;
import com.nacionservicios.emv.resilience.autoconfigure.ResilienceAutoConfiguration;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** El adaptador contra un catalogo simulado por HTTP real: mapeo, 404, reintento, circuito y timeout. */
class CatalogHttpAdapterTest {

    private static final String LANTERN = "{\"id\":8,\"name\":\"Camping Lantern\",\"price\":\"19.99\",\"currency\":\"USD\"}";

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final CountDownLatch release = new CountDownLatch(1);
    private volatile Handler handler = (n, reply) -> reply.accept(200, LANTERN);

    interface Handler {
        void handle(int call, Consumer2 reply) throws Exception;
    }

    interface Consumer2 {
        void accept(int status, String body) throws IOException;
    }

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/products", exchange -> {
            var call = calls.incrementAndGet();
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            try {
                handler.handle(call, (status, body) -> {
                    var bytes = body.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(status, bytes.length);
                    exchange.getResponseBody().write(bytes);
                });
            } catch (Exception e) {
                exchange.sendResponseHeaders(500, -1);
            } finally {
                exchange.close();
            }
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        release.countDown();
        server.stop(0);
        RequestContextHolder.resetRequestAttributes();
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        HttpClientAutoConfiguration.class,
                        ResilienceAutoConfiguration.class,
                        io.github.resilience4j.springboot.retry.autoconfigure.RetryAutoConfiguration.class,
                        io.github.resilience4j.springboot.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration.class))
                .withUserConfiguration(Aop.class, CatalogClientConfig.class, CatalogHttpAdapter.class)
                .withPropertyValues(
                        "app.basket.catalog.url=http://127.0.0.1:" + server.getAddress().getPort(),
                        "app.infra.httpclient.connect-timeout=500ms",
                        "app.infra.httpclient.read-timeout=300ms",
                        "app.infra.httpclient.relay-authorization=true",
                        "resilience4j.retry.instances.catalog.max-attempts=2",
                        "resilience4j.retry.instances.catalog.wait-duration=1ms",
                        "resilience4j.retry.instances.catalog.retry-exceptions=com.eshop.monolith.basket.domain.exception.CatalogUnavailableException",
                        "resilience4j.retry.instances.catalog.ignore-exceptions=io.github.resilience4j.circuitbreaker.CallNotPermittedException",
                        "resilience4j.circuitbreaker.instances.catalog.sliding-window-size=4",
                        "resilience4j.circuitbreaker.instances.catalog.minimum-number-of-calls=4",
                        "resilience4j.circuitbreaker.instances.catalog.failure-rate-threshold=50",
                        "resilience4j.circuitbreaker.instances.catalog.wait-duration-in-open-state=1m",
                        "resilience4j.circuitbreaker.instances.catalog.record-exceptions=com.eshop.monolith.basket.domain.exception.CatalogUnavailableException",
                        "resilience4j.circuitbreaker.instances.catalog.ignore-exceptions=com.eshop.monolith.basket.domain.exception.ProductNotFoundException");
    }

    @org.springframework.context.annotation.Configuration
    @EnableAspectJAutoProxy
    static class Aop {
    }

    @Test
    void find_whenCatalogResponds_thenMapsTheProduct() {
        runner().run(context -> {
            var product = context.getBean(ProductCatalog.class).find(8L);

            assertThat(product.name()).isEqualTo("Camping Lantern");
            assertThat(product.price()).isEqualByComparingTo("19.99");
        });
    }

    @Test
    void find_whenCatalogAnswers404_thenProductNotFoundWithoutRetrying() {
        handler = (n, reply) -> reply.accept(404, "{}");
        runner().run(context -> {
            assertThatThrownBy(() -> context.getBean(ProductCatalog.class).find(99L))
                    .isInstanceOf(ProductNotFoundException.class);
            assertThat(calls).hasValue(1);
        });
    }

    @Test
    void find_whenFirstCallFailsAndSecondWorks_thenRetriesAndSucceeds() {
        handler = (n, reply) -> {
            if (n == 1) {
                reply.accept(503, "{}");
            } else {
                reply.accept(200, LANTERN);
            }
        };
        runner().run(context -> {
            assertThat(context.getBean(ProductCatalog.class).find(8L).id()).isEqualTo(8L);
            assertThat(calls).hasValue(2);
        });
    }

    @Test
    void find_whenCatalogKeepsFailing_thenCircuitOpensAndStopsCallingIt() {
        handler = (n, reply) -> reply.accept(503, "{}");
        runner().run(context -> {
            var catalog = context.getBean(ProductCatalog.class);
            assertThatThrownBy(() -> catalog.find(8L)).isInstanceOf(CatalogUnavailableException.class);
            assertThatThrownBy(() -> catalog.find(8L)).isInstanceOf(CatalogUnavailableException.class);
            var callsWhenOpened = calls.get();

            assertThatThrownBy(() -> catalog.find(8L)).isInstanceOf(CatalogUnavailableException.class);
            assertThat(calls).hasValue(callsWhenOpened);
        });
    }

    @Test
    void find_whenCatalogIsSlow_thenTimesOutInsteadOfHanging() {
        handler = (n, reply) -> release.await(5, TimeUnit.SECONDS);
        runner().run(context -> {
            var started = System.nanoTime();

            assertThatThrownBy(() -> context.getBean(ProductCatalog.class).find(8L))
                    .isInstanceOf(CatalogUnavailableException.class);
            assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)).isLessThan(2000);
        });
    }

    @Test
    void find_whenUserCallsWithToken_thenTokenReachesTheCatalog() {
        var inbound = new MockHttpServletRequest();
        inbound.addHeader("Authorization", "Bearer user-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(inbound));
        runner().run(context -> {
            context.getBean(ProductCatalog.class).find(8L);

            assertThat(authorization).hasValue("Bearer user-token");
        });
    }
}
