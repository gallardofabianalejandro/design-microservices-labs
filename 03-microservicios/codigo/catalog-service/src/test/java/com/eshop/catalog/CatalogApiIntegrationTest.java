package com.eshop.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

/** El servicio entero (base real + seguridad real): solo entra quien trae un access token valido. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class CatalogApiIntegrationTest {

    private static final String SECRET = "test-only-secret-not-for-production-0123456789abcdef";

    private final int port;

    @Autowired
    CatalogApiIntegrationTest(@LocalServerPort int port) {
        this.port = port;
    }

    private static String token(String secret, String issuer, Instant expires) {
        return token(secret, issuer, expires, "USER");
    }

    private static String token(String secret, String issuer, Instant expires, String role) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("ana")
                .issuedAt(expires.minusSeconds(900))
                .expiresAt(expires)
                .claim("roles", List.of(role))
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private HttpStatus statusWith(String bearer) {
        var client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        var request = client.get().uri("/api/v1/products");
        if (bearer != null) {
            request = request.header("Authorization", "Bearer " + bearer);
        }
        return HttpStatus.valueOf(request.retrieve()
                .onStatus(status -> true, (req, res) -> { })
                .toBodilessEntity()
                .getStatusCode()
                .value());
    }

    @Test
    void products_whenValidToken_thenOkWithSeededCatalog() {
        var client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        var body = client.get()
                .uri("/api/v1/products")
                .header("Authorization", "Bearer " + token(SECRET, "ecosystem", Instant.now().plusSeconds(600)))
                .retrieve()
                .toEntity(String.class);

        assertThat(body.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body.getHeaders().getCacheControl()).isEqualTo("max-age=60, private");
        assertThat(body.getBody()).contains("\"totalElements\":9").contains("Camping Lantern");
    }

    @Test
    void product_whenValidTokenAndKnownId_thenReturnsIt() {
        var client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        var body = client.get()
                .uri("/api/v1/products/8")
                .header("Authorization", "Bearer " + token(SECRET, "ecosystem", Instant.now().plusSeconds(600)))
                .retrieve()
                .body(String.class);

        assertThat(body).contains("Camping Lantern").contains("\"price\":\"19.99\"");
    }

    @Test
    void product_whenUnknownId_thenNotFoundProblem() {
        var client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        var response = client.get()
                .uri("/api/v1/products/999")
                .header("Authorization", "Bearer " + token(SECRET, "ecosystem", Instant.now().plusSeconds(600)))
                .retrieve()
                .onStatus(status -> true, (req, res) -> { })
                .toEntity(String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).contains("PRODUCT_NOT_FOUND");
    }

    private org.springframework.http.ResponseEntity<String> putPrice(long id, String price, String role) {
        var client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        return client.put()
                .uri("/api/v1/products/" + id + "/price")
                .header("Authorization", "Bearer " + token(SECRET, "ecosystem", Instant.now().plusSeconds(600), role))
                .header("Content-Type", "application/json")
                .body("{\"price\":\"" + price + "\"}")
                .retrieve()
                .onStatus(status -> true, (req, res) -> { })
                .toEntity(String.class);
    }

    @Test
    void changePrice_whenAdmin_thenUpdatesAndNextReadShowsIt() {
        var client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        var read = client.get().uri("/api/v1/products/9")
                .header("Authorization", "Bearer " + token(SECRET, "ecosystem", Instant.now().plusSeconds(600)));
        read.retrieve().body(String.class);

        var changed = putPrice(9, "33.30", "ADMIN");

        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(changed.getBody()).contains("\"price\":\"33.30\"");
        assertThat(read.retrieve().body(String.class)).contains("\"price\":\"33.30\"");
    }

    @Test
    void changePrice_whenPlainUser_thenForbidden() {
        assertThat(putPrice(9, "1.00", "USER").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void changePrice_whenUnknownProduct_thenNotFound() {
        assertThat(putPrice(999, "1.00", "ADMIN").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void changePrice_whenNegative_thenUnprocessable() {
        assertThat(putPrice(9, "-1.00", "ADMIN").getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void products_whenNoToken_thenUnauthorized() {
        assertThat(statusWith(null)).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void products_whenTokenExpired_thenUnauthorized() {
        assertThat(statusWith(token(SECRET, "ecosystem", Instant.now().minusSeconds(120))))
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void products_whenTokenSignedWithOtherSecret_thenUnauthorized() {
        assertThat(statusWith(token("another-secret-that-is-long-enough-0123456789", "ecosystem", Instant.now().plusSeconds(600))))
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void products_whenTokenFromOtherIssuer_thenUnauthorized() {
        assertThat(statusWith(token(SECRET, "intruso", Instant.now().plusSeconds(600))))
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void health_whenNoToken_thenReadinessIsPublic() {
        var client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        var status = client.get()
                .uri("/actuator/health/readiness")
                .retrieve()
                .toBodilessEntity()
                .getStatusCode();

        assertThat(status).isEqualTo(HttpStatus.OK);
    }
}
