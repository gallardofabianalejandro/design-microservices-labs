package com.eshop.bff.infrastructure.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Upstreams (URL base) y limites de las llamadas salientes: timeouts cortos, concurrencia de catalog y pagina de pedidos. */
@ConfigurationProperties(prefix = "app.bff")
public record BffProperties(
        String catalogUrl,
        String basketUrl,
        String orderingUrl,
        Duration connectTimeout,
        Duration readTimeout,
        int catalogMaxConcurrency,
        int ordersPageSize) {
}
