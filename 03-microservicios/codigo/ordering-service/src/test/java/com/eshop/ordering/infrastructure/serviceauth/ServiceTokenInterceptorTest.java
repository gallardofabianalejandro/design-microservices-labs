package com.eshop.ordering.infrastructure.serviceauth;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class ServiceTokenInterceptorTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";
    private final ServiceTokenInterceptor interceptor = new ServiceTokenInterceptor(
            new ServiceAuthProperties(SECRET, "ecosystem", "eshop-api", "ordering-service", Duration.ofSeconds(60)), Clock.systemUTC());
    private final ClientHttpRequestExecution execution = (req, body) -> new MockClientHttpResponse(new byte[0], 200);

    @Test
    void intercept_whenNoAuthorization_thenAddsAServiceJwtWithInternalScopeAndTheConfiguredClaims() throws Exception {
        var request = new MockClientHttpRequest(HttpMethod.POST, java.net.URI.create("http://x/y"));

        interceptor.intercept(request, new byte[0], execution);

        var token = java.util.Objects.requireNonNull(request.getHeaders().getFirst("Authorization")).substring("Bearer ".length());
        var decoded = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build().decode(token);
        assertThat(decoded.getSubject()).isEqualTo("ordering-service");
        assertThat(decoded.<String>getClaim("iss")).isEqualTo("ecosystem");
        assertThat(decoded.<String>getClaim("scope")).isEqualTo("internal");
        assertThat(decoded.getAudience()).containsExactly("eshop-api");
    }

    @Test
    void intercept_whenAuthorizationAlreadyPresent_thenKeepsIt() throws Exception {
        var request = new MockClientHttpRequest(HttpMethod.POST, java.net.URI.create("http://x/y"));
        request.getHeaders().setBearerAuth("user-token");

        interceptor.intercept(request, new byte[0], execution);

        assertThat(request.getHeaders().getFirst("Authorization")).isEqualTo("Bearer user-token");
    }
}
