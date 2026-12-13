package com.eshop.monolith.identity.infrastructure.config;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Clave privada RSA (PEM PKCS#8) con la que identity firma los access tokens; sin ella se genera una al arrancar. */
@ConfigurationProperties(prefix = "app.auth.signing-key")
public record SigningKeyProperties(@Nullable String privatePem) {
}
