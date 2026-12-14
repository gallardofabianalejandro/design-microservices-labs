package com.eshop.gateway.infrastructure.gateway;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Destinos de cada upstream (por env, con defaults para correr en la red del compose) y limites del gateway. */
@ConfigurationProperties("app.gateway")
public record GatewayProperties(
        @DefaultValue("http://catalog-service:8080") String catalogUrl,
        @DefaultValue("http://basket-service:8080") String basketUrl,
        @DefaultValue("http://ordering-service:8080") String orderingUrl,
        @DefaultValue("http://monolith:8080") String identityUrl,
        @DefaultValue("http://bff-service:8080") String bffUrl,
        @DefaultValue("8s") Duration bffTimeout,
        @DefaultValue CheckoutRateLimit checkoutRateLimit,
        @DefaultValue Resilience resilience) {

    /** Tope de POST /api/v1/orders por usuario (claim sub). */
    public record CheckoutRateLimit(@DefaultValue("30") long capacity, @DefaultValue("1m") Duration period) { }

    /** Timeout y circuit breaker aplicados a cada upstream por separado. */
    public record Resilience(
            @DefaultValue("5s") Duration timeout,
            @DefaultValue("10") int slidingWindowSize,
            @DefaultValue("5") int minimumCalls,
            @DefaultValue("50") float failureRateThreshold,
            @DefaultValue("10s") Duration waitInOpenState) { }
}
