package com.eshop.ordering.infrastructure.config;

import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Como valida este servicio los access tokens que emite identity: con la clave publica de su JWKS (RS256, preferido) o,
 * sin jwksUri, con un secreto HS256 compartido. El emisor esperado es el mismo en ambos casos.
 */
@ConfigurationProperties(prefix = "app.resource.jwt")
public record JwtResourceProperties(
        @Nullable String secret, @DefaultValue("ecosystem") String issuer, @Nullable String jwksUri) {

    private static final int MIN_SECRET_BYTES = 32;

    public JwtResourceProperties {
        boolean hasJwks = jwksUri != null && !jwksUri.isBlank();
        boolean hasSecret = secret != null && secret.getBytes(StandardCharsets.UTF_8).length >= MIN_SECRET_BYTES;
        if (!hasJwks && !hasSecret) {
            throw new IllegalArgumentException("app.resource.jwt.jwks-uri o app.resource.jwt.secret (minimo "
                    + MIN_SECRET_BYTES + " bytes) es obligatorio");
        }
    }

    public boolean usesJwks() {
        return jwksUri != null && !jwksUri.isBlank();
    }
}
