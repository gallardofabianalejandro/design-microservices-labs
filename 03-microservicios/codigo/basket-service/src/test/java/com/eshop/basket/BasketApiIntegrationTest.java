package com.eshop.basket;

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
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

/** El servicio entero (base real + seguridad real): solo entra quien trae un access token valido; el usuario sale del token. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfig.class, FakeCatalogConfig.class})
@ActiveProfiles("test")
class BasketApiIntegrationTest {

    private static final String SECRET = "test-only-secret-not-for-production-0123456789abcdef";

    private final RestClient client;

    @Autowired
    BasketApiIntegrationTest(@LocalServerPort int port) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    private static String token(String secret, String issuer, Instant expires, String user) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user)
                .issuedAt(expires.minusSeconds(900))
                .expiresAt(expires)
                .claim("roles", List.of("USER"))
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static String valid(String user) {
        return token(SECRET, "ecosystem", Instant.now().plusSeconds(600), user);
    }

    private ResponseEntity<String> call(HttpMethod method, String uri, String bearer, String ifMatch, String body) {
        var request = client.method(method).uri(uri);
        if (bearer != null) {
            request = request.header("Authorization", "Bearer " + bearer);
        }
        if (ifMatch != null) {
            request = request.header("If-Match", ifMatch);
        }
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        return request.retrieve().onStatus(status -> true, (req, res) -> { }).toEntity(String.class);
    }

    @Test
    void cart_whenNoTokenExpiredOtherSecretOrOtherIssuer_thenUnauthorized() {
        assertThat(call(HttpMethod.GET, "/api/v1/cart", null, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var expired = token(SECRET, "ecosystem", Instant.now().minusSeconds(60), "ana");
        assertThat(call(HttpMethod.GET, "/api/v1/cart", expired, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var otherSecret = token("otro-secreto-otro-secreto-otro-secreto-123", "ecosystem", Instant.now().plusSeconds(600), "ana");
        assertThat(call(HttpMethod.GET, "/api/v1/cart", otherSecret, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var otherIssuer = token(SECRET, "intruso", Instant.now().plusSeconds(600), "ana");
        assertThat(call(HttpMethod.GET, "/api/v1/cart", otherIssuer, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void cart_whenUserAddsAndClears_thenEachStepUsesTheVersionAndIsolatesUsers() {
        var ana = valid("ana-" + System.nanoTime());
        var empty = call(HttpMethod.GET, "/api/v1/cart", ana, null, null);
        assertThat(empty.getHeaders().getETag()).isEqualTo("\"0\"");

        var added = call(HttpMethod.PUT, "/api/v1/cart/items/8", ana, "\"0\"", "{\"quantity\":2}");
        assertThat(added.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(added.getHeaders().getETag()).isEqualTo("\"1\"");
        assertThat(added.getBody()).contains("\"total\":\"39.98\"");

        var other = valid("otra-" + System.nanoTime());
        assertThat(call(HttpMethod.GET, "/api/v1/cart", other, null, null).getBody()).contains("\"items\":[]");

        assertThat(call(HttpMethod.DELETE, "/api/v1/cart", ana, null, null).getStatusCode().value()).isEqualTo(428);
        assertThat(call(HttpMethod.DELETE, "/api/v1/cart", ana, "\"0\"", null).getStatusCode().value()).isEqualTo(412);
        assertThat(call(HttpMethod.DELETE, "/api/v1/cart", ana, "\"1\"", null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, "/api/v1/cart", ana, null, null).getBody()).contains("\"items\":[]");
    }

    @Test
    void cart_whenProductDoesNotExist_thenNotFoundProblem() {
        var ana = valid("ana-" + System.nanoTime());

        var response = call(HttpMethod.PUT, "/api/v1/cart/items/999", ana, "\"0\"", "{\"quantity\":1}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).contains("PRODUCT_NOT_FOUND");
    }
}
