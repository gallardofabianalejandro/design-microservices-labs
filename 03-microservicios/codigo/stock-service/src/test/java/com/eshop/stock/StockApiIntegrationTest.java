package com.eshop.stock;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.client.RestClient;

/** El servicio entero con base y seguridad reales: solo el token de servicio (scope internal) entra a /api/v1. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class StockApiIntegrationTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";
    private static long nextProduct = 7000;

    private final RestClient client;
    private final JdbcTemplate jdbc;
    private final TransactionOperations tx;

    @Autowired
    StockApiIntegrationTest(@LocalServerPort int port, JdbcTemplate jdbc, TransactionOperations tx) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        this.jdbc = jdbc;
        this.tx = tx;
    }

    private static String token(String secret, Instant expires, String subject, String scope) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder()
                .issuer("ecosystem")
                .subject(subject)
                .issuedAt(expires.minusSeconds(900))
                .expiresAt(expires);
        if (scope != null) {
            claims.claim("scope", scope);
        }
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    private static String internal() {
        return token(SECRET, Instant.now().plusSeconds(600), "ordering-service", "internal");
    }

    private ResponseEntity<String> call(HttpMethod method, String uri, String bearer, String key, String body) {
        var request = client.method(method).uri(uri);
        if (bearer != null) {
            request = request.header("Authorization", "Bearer " + bearer);
        }
        if (key != null) {
            request = request.header("Idempotency-Key", key);
        }
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        return request.retrieve().onStatus(status -> true, (req, res) -> { }).toEntity(String.class);
    }

    private synchronized long product(int stock) {
        var id = nextProduct++;
        tx.executeWithoutResult(status -> jdbc.update("insert into stock.stock_items (product_id, available) values (?, ?)", id, stock));
        return id;
    }

    private static String body(UUID order, long product, int quantity) {
        return "{\"orderId\":\"" + order + "\",\"lines\":[{\"productId\":" + product + ",\"quantity\":" + quantity + "}]}";
    }

    private ResponseEntity<String> reserve(String key, String body) {
        return call(HttpMethod.POST, "/api/v1/reservations", internal(), key, body);
    }

    private int available(long product) {
        var response = call(HttpMethod.GET, "/api/v1/stock/" + product, internal(), null, null);
        return Integer.parseInt(response.getBody().replaceAll(".*\"available\":(\\d+).*", "$1"));
    }

    @Test
    void api_whenNoTokenExpiredOrForged_thenUnauthorized() {
        assertThat(call(HttpMethod.GET, "/api/v1/stock/1", null, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var expired = token(SECRET, Instant.now().minusSeconds(60), "ordering-service", "internal");
        assertThat(call(HttpMethod.GET, "/api/v1/stock/1", expired, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var forged = token("otro-secreto-otro-secreto-otro-secreto-123", Instant.now().plusSeconds(600), "ordering-service", "internal");
        assertThat(call(HttpMethod.GET, "/api/v1/stock/1", forged, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void api_whenUserTokenWithoutInternalScope_thenForbiddenOnEveryEndpoint() {
        var user = token(SECRET, Instant.now().plusSeconds(600), "ana", null);
        var other = token(SECRET, Instant.now().plusSeconds(600), "ana", "read write");
        var order = UUID.randomUUID();

        for (var bearer : new String[] {user, other}) {
            assertThat(call(HttpMethod.GET, "/api/v1/stock/1", bearer, null, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(call(HttpMethod.POST, "/api/v1/reservations", bearer, "k", body(order, 1, 1)).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(call(HttpMethod.POST, "/api/v1/reservations/" + order + "/release", bearer, null, null).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(call(HttpMethod.POST, "/api/v1/reservations/" + order + "/commit", bearer, null, null).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    @Test
    void health_whenAnonymous_thenUp() {
        var response = call(HttpMethod.GET, "/actuator/health", null, null, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("UP");
    }

    @Test
    void reserve_whenStockSuffices_then201ThenReplay200WithSameReservation() {
        var p = product(10);
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();

        var first = reserve(key, body(order, p, 3));
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(first.getBody()).contains("\"orderId\":\"" + order + "\"").contains("\"status\":\"RESERVED\"").contains("reservationId");
        assertThat(available(p)).isEqualTo(7);

        var again = reserve(key, body(order, p, 3));
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(again.getBody()).isEqualTo(first.getBody());
        var otherKeySameOrder = reserve(UUID.randomUUID().toString(), body(order, p, 3));
        assertThat(otherKeySameOrder.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(otherKeySameOrder.getBody()).isEqualTo(first.getBody());
        assertThat(available(p)).isEqualTo(7);
    }

    @Test
    void reserve_whenKeyReusedWithAnotherBody_then422() {
        var p = product(10);
        var key = UUID.randomUUID().toString();
        assertThat(reserve(key, body(UUID.randomUUID(), p, 1)).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        var reused = reserve(key, body(UUID.randomUUID(), p, 1));

        assertThat(reused.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(reused.getHeaders().getContentType().toString()).startsWith("application/problem+json");
        assertThat(reused.getBody()).contains("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    void reserve_whenOutOfStock_then409AndNothingDiscounted() {
        var p = product(2);

        var response = reserve(UUID.randomUUID().toString(), body(UUID.randomUUID(), p, 3));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getHeaders().getContentType().toString()).startsWith("application/problem+json");
        assertThat(response.getBody()).contains("OUT_OF_STOCK");
        assertThat(available(p)).isEqualTo(2);
    }

    @Test
    void reserve_whenKeyMissingOrBodyInvalid_then422OrMalformed400() {
        var p = product(2);
        var order = UUID.randomUUID();

        assertThat(call(HttpMethod.POST, "/api/v1/reservations", internal(), null, body(order, p, 1)).getBody())
                .contains("IDEMPOTENCY_KEY_REQUIRED");
        assertThat(reserve("k", body(order, p, 0)).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(reserve("k", "{\"orderId\":\"" + order + "\",\"lines\":[]}").getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(reserve("k", "{\"lines\":[{\"productId\":1,\"quantity\":1}]}").getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(reserve("k", "no es json").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void release_whenCalledTwiceOrUnknown_then204AndStockReturnsOnce() {
        var p = product(10);
        var order = UUID.randomUUID();
        reserve(UUID.randomUUID().toString(), body(order, p, 4));
        assertThat(available(p)).isEqualTo(6);

        assertThat(call(HttpMethod.POST, "/api/v1/reservations/" + order + "/release", internal(), null, null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, "/api/v1/reservations/" + order + "/release", internal(), null, null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, "/api/v1/reservations/" + UUID.randomUUID() + "/release", internal(), null, null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(available(p)).isEqualTo(10);
    }

    @Test
    void commit_whenReserved_then204AndStockStaysDiscounted() {
        var p = product(10);
        var order = UUID.randomUUID();
        reserve(UUID.randomUUID().toString(), body(order, p, 4));

        assertThat(call(HttpMethod.POST, "/api/v1/reservations/" + order + "/commit", internal(), null, null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, "/api/v1/reservations/" + order + "/commit", internal(), null, null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        call(HttpMethod.POST, "/api/v1/reservations/" + order + "/release", internal(), null, null);

        assertThat(available(p)).isEqualTo(6);
    }

    @Test
    void stock_whenProductKnownOrNot_then200Or404() {
        var known = call(HttpMethod.GET, "/api/v1/stock/1", internal(), null, null);
        assertThat(known.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(known.getBody()).contains("\"productId\":1").contains("\"available\":");

        var unknown = call(HttpMethod.GET, "/api/v1/stock/987654321", internal(), null, null);
        assertThat(unknown.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(unknown.getBody()).contains("STOCK_ITEM_NOT_FOUND");
    }
}
