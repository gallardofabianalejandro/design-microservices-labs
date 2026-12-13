package com.eshop.monolith.identity.infrastructure.config;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Clave con la que identity firma los access tokens: {@code privatePem} (PKCS#8; sin ella se genera una al arrancar,
 * salvo que {@code required}), {@code previousPublicPem} (X.509) para rotar sin cortar sesiones y {@code audience} del token.
 */
@ConfigurationProperties(prefix = "app.auth.signing-key")
public record SigningKeyProperties(
        @Nullable String privatePem,
        @Nullable String previousPublicPem,
        @DefaultValue("false") boolean required,
        @DefaultValue("eshop-api") String audience) {
}
