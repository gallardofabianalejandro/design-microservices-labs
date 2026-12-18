package com.eshop.catalog.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/** Habilita @PreAuthorize: el cambio de precio es solo para el rol ADMIN del token. */
@Configuration
@EnableMethodSecurity
public class MethodSecurityConfig {}
