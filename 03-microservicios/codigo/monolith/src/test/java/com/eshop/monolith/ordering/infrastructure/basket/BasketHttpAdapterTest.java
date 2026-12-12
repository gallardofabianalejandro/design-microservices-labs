package com.eshop.monolith.ordering.infrastructure.basket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.ordering.domain.exception.CartChangedException;
import com.eshop.monolith.ordering.domain.exception.CartUnavailableException;
import com.eshop.monolith.ordering.domain.port.out.CartClient;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** El adaptador contra un basket-service simulado por HTTP real: lectura, reintento solo en GET, circuito, timeout y vaciado con If-Match. */
class BasketHttpAdapterTest {

    private static final String CART = "{\"items\":[{\"productId\":8,\"name\":\"Camping Lantern\",\"unitPrice\":\"19.99\",\"quantity\":2,\"subtotal\":\"39.98\"}],\"total\":\"39.98\",\"currency\":\"USD\",\"version\":4}";

    private HttpServer server;
    private final AtomicInteger gets = new AtomicInteger();
    private final AtomicInteger deletes = new AtomicInteger();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> ifMatch = new AtomicReference<>();
    private final CountDownLatch release = new CountDownLatch(1);
    private volatile int getStatus = 200;
    private volatile int deleteStatus = 204;
    private volatile boolean slowGet;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/cart", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            try {
                if ("GET".equals(exchange.getRequestMethod())) {
                    var call = gets.incrementAndGet();
                    if (slowGet) {
                        release.await(5, TimeUnit.SECONDS);
                    }
                    var status = getStatus == 0 ? (call == 1 ? 503 : 200) : getStatus;
                    var bytes = (status == 200 ? CART : "{}").getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(status, bytes.length);
                    exchange.getResponseBody().write(bytes);
                } else {
                    deletes.incrementAndGet();
                    ifMatch.set(exchange.getRequestHeaders().getFirst("If-Match"));
                    exchange.sendResponseHeaders(deleteStatus, -1);
                }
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
                .withUserConfiguration(Aop.class, BasketClientConfig.class, BasketHttpAdapter.class)
                .withPropertyValues(
                        "app.ordering.basket.url=http://127.0.0.1:" + server.getAddress().getPort(),
                        "app.infra.httpclient.connect-timeout=500ms",
                        "app.infra.httpclient.read-timeout=300ms",
                        "app.infra.httpclient.relay-authorization=true",
                        "resilience4j.retry.instances.basket.max-attempts=2",
                        "resilience4j.retry.instances.basket.wait-duration=1ms",
                        "resilience4j.retry.instances.basket.retry-exceptions=com.eshop.monolith.ordering.domain.exception.CartUnavailableException",
                        "resilience4j.retry.instances.basket.ignore-exceptions=io.github.resilience4j.circuitbreaker.CallNotPermittedException",
                        "resilience4j.circuitbreaker.instances.basket.sliding-window-size=4",
                        "resilience4j.circuitbreaker.instances.basket.minimum-number-of-calls=4",
                        "resilience4j.circuitbreaker.instances.basket.failure-rate-threshold=50",
                        "resilience4j.circuitbreaker.instances.basket.wait-duration-in-open-state=1m",
                        "resilience4j.circuitbreaker.instances.basket.record-exceptions=com.eshop.monolith.ordering.domain.exception.CartUnavailableException");
    }

    @org.springframework.context.annotation.Configuration
    @EnableAspectJAutoProxy
    static class Aop {
    }

    @Test
    void current_whenBasketResponds_thenMapsLinesAndVersion() {
        runner().run(context -> {
            var cart = context.getBean(CartClient.class).current();

            assertThat(cart.version()).isEqualTo(4);
            assertThat(cart.lines()).singleElement().satisfies(line -> {
                assertThat(line.productName()).isEqualTo("Camping Lantern");
                assertThat(line.quantity()).isEqualTo(2);
                assertThat(line.price()).isEqualByComparingTo("19.99");
            });
        });
    }

    @Test
    void current_whenFirstCallFailsAndSecondWorks_thenRetriesBecauseItIsAGet() {
        getStatus = 0;
        runner().run(context -> {
            assertThat(context.getBean(CartClient.class).current().version()).isEqualTo(4);
            assertThat(gets).hasValue(2);
        });
    }

    @Test
    void current_whenBasketKeepsFailing_thenCircuitOpensAndStopsCalling() {
        getStatus = 503;
        runner().run(context -> {
            var client = context.getBean(CartClient.class);
            assertThatThrownBy(client::current).isInstanceOf(CartUnavailableException.class);
            assertThatThrownBy(client::current).isInstanceOf(CartUnavailableException.class);
            var callsWhenOpened = gets.get();

            assertThatThrownBy(client::current).isInstanceOf(CartUnavailableException.class);
            assertThat(gets).hasValue(callsWhenOpened);
        });
    }

    @Test
    void current_whenBasketIsSlow_thenTimesOutInsteadOfHanging() {
        slowGet = true;
        runner().run(context -> {
            var started = System.nanoTime();

            assertThatThrownBy(() -> context.getBean(CartClient.class).current()).isInstanceOf(CartUnavailableException.class);
            assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)).isLessThan(2000);
        });
    }

    @Test
    void current_whenUserCallsWithToken_thenTokenReachesBasket() {
        var inbound = new MockHttpServletRequest();
        inbound.addHeader("Authorization", "Bearer user-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(inbound));
        runner().run(context -> {
            context.getBean(CartClient.class).current();

            assertThat(authorization).hasValue("Bearer user-token");
        });
    }

    @Test
    void clear_whenVersionMatches_thenSendsIfMatchWithTheVersion() {
        runner().run(context -> {
            context.getBean(CartClient.class).clear(4);

            assertThat(ifMatch).hasValue("\"4\"");
            assertThat(deletes).hasValue(1);
        });
    }

    @Test
    void clear_whenCartChangedMeanwhile_thenCartChangedException() {
        deleteStatus = 412;
        runner().run(context -> assertThatThrownBy(() -> context.getBean(CartClient.class).clear(4))
                .isInstanceOf(CartChangedException.class));
    }

    @Test
    void clear_whenBasketFails_thenUnavailableAndIsNotRetried() {
        deleteStatus = 503;
        runner().run(context -> {
            assertThatThrownBy(() -> context.getBean(CartClient.class).clear(4)).isInstanceOf(CartUnavailableException.class);
            assertThat(deletes).hasValue(1);
        });
    }
}
