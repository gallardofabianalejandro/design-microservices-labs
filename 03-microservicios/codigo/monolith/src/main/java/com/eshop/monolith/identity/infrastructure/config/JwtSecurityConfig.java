package com.eshop.monolith.identity.infrastructure.config;

import com.nacionservicios.emv.jwt.autoconfigure.JwtProperties;
import com.nacionservicios.emv.jwt.filter.JwtAuthFilter;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.util.AntPathMatcher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/** Cadena stateless: access token en Authorization: Bearer; el refresh viaja en cookie HttpOnly. */
@Configuration
@ConditionalOnProperty(prefix = "app.auth", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(AuthProperties.class)
public class JwtSecurityConfig {

    @Bean
    SecurityFilterChain jwtFilterChain(HttpSecurity http, JwtDecoder accessTokenDecoder, JwtProperties jwt)
            throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.requestMatchers(jwt.excludedPaths().toArray(String[]::new))
                        .permitAll()
                        .requestMatchers("/error", "/actuator/health/**", "/actuator/info", "/.well-known/jwks.json")
                        .permitAll()
                        // El shell del SPA y sus assets son publicos; la API sigue protegida.
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                .oauth2ResourceServer(oauth -> oauth.bearerTokenResolver(ignoringPublicPaths(jwt))
                        .jwt(jwtConfig -> jwtConfig.decoder(accessTokenDecoder)
                        .jwtAuthenticationConverter(rolesConverter())))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }

    /** Login, refresh y demas rutas publicas ignoran un Bearer vencido que el cliente aun mande. */
    private static BearerTokenResolver ignoringPublicPaths(JwtProperties jwt) {
        var matcher = new AntPathMatcher();
        var delegate = new DefaultBearerTokenResolver();
        return request -> jwt.excludedPaths().stream().anyMatch(p -> matcher.match(p, request.getRequestURI()))
                ? null
                : delegate.resolve(request);
    }

    private static JwtAuthenticationConverter rolesConverter() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<String> roles = jwt.getClaimAsStringList("roles");
            return (roles == null ? List.<String>of() : roles).stream()
                    .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
        });
        return converter;
    }

    /**
     * Las credenciales las valida AuthUseCaseImpl, no Spring Security. Declarar este bean evita que Boot cree su
     * usuario por defecto con contraseña aleatoria (que ni se usa ni debería existir).
     */
    @Bean
    UserDetailsService noUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("Autenticación por usuario/contraseña no disponible aquí");
        };
    }

    /** El starter registra su filtro HS256 como filtro de servlet; aca se apaga: los access tokens se validan con el decoder RS256. */
    @Bean
    FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(JwtAuthFilter filter) {
        var registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
