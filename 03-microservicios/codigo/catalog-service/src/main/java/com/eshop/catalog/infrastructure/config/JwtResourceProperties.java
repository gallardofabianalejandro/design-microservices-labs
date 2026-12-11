package com.eshop.catalog.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Como valida este servicio los access tokens que emite identity: secreto HS256 compartido y emisor esperado. */
@ConfigurationProperties(prefix = "app.catalog.jwt")
public record JwtResourceProperties(String secret, @DefaultValue("ecosystem") String issuer) {

    private static final int MIN_SECRET_BYTES = 32;

    public JwtResourceProperties {
        if (secret == null || secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "app.catalog.jwt.secret es obligatorio y debe tener al menos " + MIN_SECRET_BYTES + " bytes");
        }
    }
}
