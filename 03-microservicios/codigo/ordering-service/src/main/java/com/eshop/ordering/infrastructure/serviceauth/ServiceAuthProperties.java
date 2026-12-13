package com.eshop.ordering.infrastructure.serviceauth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Credenciales con las que este servicio llama a otros desde segundo plano (mismo secreto HS256 que valida el resto). */
@ConfigurationProperties(prefix = "app.ordering.service-auth")
public record ServiceAuthProperties(
        String secret,
        @DefaultValue("ecosystem") String issuer,
        @DefaultValue("eshop-api") String audience,
        @DefaultValue("ordering-service") String subject,
        @DefaultValue("60s") Duration ttl) {
}
