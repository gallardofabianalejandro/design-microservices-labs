package com.eshop.gateway.infrastructure.gateway;

import static org.springframework.cloud.gateway.server.mvc.filter.AfterFilterFunctions.addResponseHeader;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.method;
import static org.springframework.web.servlet.function.RequestPredicates.path;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.RequestPredicate;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/** Tabla de rutas: path -> upstream, con circuit breaker y fallback por upstream. No transforma cuerpos. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GatewayProperties.class)
class GatewayRoutesConfig {

    private static final String BFF_CIRCUIT = "bff";

    @Bean
    RouterFunction<ServerResponse> gatewayRoutes(GatewayProperties properties, CircuitBreakerFactory<?, ?> breakers) {
        var limit = properties.checkoutRateLimit();
        var checkoutLimiter = new CheckoutRateLimitFilter(limit.capacity(), limit.period());
        long retryAfter = Math.max(1, properties.resilience().waitInOpenState().toSeconds());

        return route("checkout", method(HttpMethod.POST).and(path("/api/v1/orders")), "ordering-service",
                        properties.orderingUrl(), "ordering", retryAfter, breakers, checkoutLimiter)
                .and(route("catalog", path("/api/v1/products/**"), "catalog-service",
                        properties.catalogUrl(), "catalog", retryAfter, breakers))
                .and(route("basket", path("/api/v1/cart/**"), "basket-service",
                        properties.basketUrl(), "basket", retryAfter, breakers))
                .and(route("bff-order-detail", path("/api/v1/orders/*/detail"), "bff-service",
                        properties.bffUrl(), BFF_CIRCUIT, retryAfter, breakers))
                .and(route("ordering", path("/api/v1/orders/**"), "ordering-service",
                        properties.orderingUrl(), "ordering", retryAfter, breakers))
                .and(route("identity", path("/api/auth/**").or(path("/.well-known/**")), "identity",
                        properties.identityUrl(), "identity", retryAfter, breakers))
                .and(route("bff", path("/graphql"), "bff-service",
                        properties.bffUrl(), BFF_CIRCUIT, retryAfter, breakers));
    }

    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> upstreamCircuitBreakers(GatewayProperties properties) {
        var resilience = properties.resilience();
        var circuit = CircuitBreakerConfig.custom()
                .slidingWindowSize(resilience.slidingWindowSize())
                .minimumNumberOfCalls(resilience.minimumCalls())
                .failureRateThreshold(resilience.failureRateThreshold())
                .waitDurationInOpenState(resilience.waitInOpenState())
                .build();
        var timeLimiter = TimeLimiterConfig.custom().timeoutDuration(resilience.timeout()).build();
        var bffTimeLimiter = TimeLimiterConfig.custom().timeoutDuration(properties.bffTimeout()).build();
        return factory -> {
            factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                    .circuitBreakerConfig(circuit)
                    .timeLimiterConfig(timeLimiter)
                    .build());
            factory.configure(
                    builder -> builder.circuitBreakerConfig(circuit).timeLimiterConfig(bffTimeLimiter), BFF_CIRCUIT);
        };
    }

    @SafeVarargs
    private static RouterFunction<ServerResponse> route(
            String routeId,
            RequestPredicate predicate,
            String upstreamName,
            String upstreamUrl,
            String circuitId,
            long retryAfterSeconds,
            CircuitBreakerFactory<?, ?> breakers,
            HandlerFilterFunction<ServerResponse, ServerResponse>... outerFilters) {
        var builder = GatewayRouterFunctions.route(routeId).route(predicate, http());
        for (var outer : outerFilters) {
            builder.filter(outer);
        }
        return builder
                .before(uri(upstreamUrl))
                .filter(new UpstreamFallbackFilter(upstreamName, retryAfterSeconds))
                .filter(new UpstreamCircuitBreakerFilter(breakers, circuitId))
                .after(addResponseHeader("X-Upstream", upstreamName))
                .after((request, response) -> {
                    response.headers().remove("X-Request-Id");
                    return response;
                })
                .build();
    }
}
