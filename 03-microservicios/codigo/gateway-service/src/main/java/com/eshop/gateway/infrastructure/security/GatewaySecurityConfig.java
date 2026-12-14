package com.eshop.gateway.infrastructure.security;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;

/**
 * Valida el JWT en /api/v1/** y /graphql (decoder del starter: JWKS o secreto) y deja publicos auth, JWKS y health.
 * El Authorization se reenvia intacto; todo lo demas queda denegado.
 */
@Configuration(proxyBeanMethods = false)
class GatewaySecurityConfig {

    /** En estas rutas el Authorization se ignora (no se valida) y se reenvia tal cual. */
    private static final List<String> PUBLIC_PATHS =
            List.of("/api/auth/**", "/.well-known/**", "/actuator/health/**", "/actuator/health");

    @Bean
    SecurityFilterChain gatewaySecurityFilterChain(HttpSecurity http, JwtDecoder decoder, JsonMapper mapper)
            throws Exception {
        var writer = new ProblemJsonWriter(mapper);
        var defaultResolver = new DefaultBearerTokenResolver();
        var publicMatcher = new OrRequestMatcher(PUBLIC_PATHS.stream()
                .<RequestMatcher>map(PathPatternRequestMatcher.withDefaults()::matcher)
                .toList());
        BearerTokenResolver resolver = request -> publicMatcher.matches(request) ? null : defaultResolver.resolve(request);
        return http.csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS.toArray(String[]::new))
                        .permitAll()
                        .requestMatchers("/api/v1/**", "/graphql")
                        .authenticated()
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(resource -> resource
                        .bearerTokenResolver(resolver)
                        .jwt(jwt -> jwt.decoder(decoder))
                        .authenticationEntryPoint((request, response, e) -> writer.write(
                                response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Token ausente, vencido o invalido"))
                        .accessDeniedHandler((request, response, e) -> writer.write(
                                response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Acceso denegado")))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, e) -> writer.write(
                                response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Token ausente, vencido o invalido"))
                        .accessDeniedHandler((request, response, e) -> writer.write(
                                response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Acceso denegado")))
                .build();
    }
}
