package com.eshop.payment.infrastructure.config;

import com.nacionservicios.emv.security.autoconfigure.SecurityProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/**
 * Servicio solo para otros servicios: valida el JWT con el decoder del starter (HS256, secreto compartido) y exige el
 * scope internal en toda la API. Un token de usuario sin ese scope recibe 403.
 */
@Configuration(proxyBeanMethods = false)
class InternalSecurityConfig {

    static final String INTERNAL = "SCOPE_internal";

    @Bean
    SecurityFilterChain internalOnlyFilterChain(HttpSecurity http, JwtDecoder decoder, SecurityProperties properties)
            throws Exception {
        var publicPaths = properties.resource().publicPaths().toArray(String[]::new);
        return http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.requestMatchers(publicPaths)
                        .permitAll()
                        .requestMatchers("/api/v1/**")
                        .hasAuthority(INTERNAL)
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.decoder(decoder)))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

}
