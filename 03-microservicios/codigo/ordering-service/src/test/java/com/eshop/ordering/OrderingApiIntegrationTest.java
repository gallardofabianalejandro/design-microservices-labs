package com.eshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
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

/** El servicio entero (base real + seguridad real) con el carrito simulado: el usuario sale del token y la idempotencia es de la base. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfig.class, FakeCartConfig.class, FakeServicesConfig.class})
@ActiveProfiles("test")
class OrderingApiIntegrationTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";
    private static final String ADDRESS =
            "{\"shippingAddress\":{\"firstName\":\"Ana\",\"lastName\":\"Perez\",\"emailAddress\":\"ana@example.com\",\"addressLine\":\"Calle 1\"}}";
    private static final String OTHER_ADDRESS = ADDRESS.replace("Calle 1", "Calle 2");

    private final RestClient client;
    private final FakeCartConfig.FakeCarts carts;
    private final JdbcTemplate jdbc;

    @Autowired
    OrderingApiIntegrationTest(@LocalServerPort int port, FakeCartConfig.FakeCarts carts, JdbcTemplate jdbc) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        this.carts = carts;
        this.jdbc = jdbc;
    }

    @AfterEach
    void cartServiceBackUp() {
        carts.down(false);
    }

    private int orderPlacedEvents(String user) {
        return jdbc.queryForObject("select count(*) from outbox_events where event_type = 'com.eshop.ordering.order.placed.v1' and payload like ?",
                Integer.class, "%\"userName\":\"" + user + "\"%");
    }

    private static String token(String secret, String issuer, Instant expires, String user) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user)
                .issuedAt(expires.minusSeconds(900))
                .expiresAt(expires)
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static String newUser() {
        return "u" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String valid(String user) {
        return token(SECRET, "ecosystem", Instant.now().plusSeconds(600), user);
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

    private ResponseEntity<String> checkout(String user, String key, String address) {
        return call(HttpMethod.POST, "/api/v1/orders", valid(user), key, address);
    }

    @Test
    void orders_whenNoTokenExpiredOrOtherSecret_thenUnauthorized() {
        assertThat(call(HttpMethod.GET, "/api/v1/orders", null, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var expired = token(SECRET, "ecosystem", Instant.now().minusSeconds(60), "ana");
        assertThat(call(HttpMethod.GET, "/api/v1/orders", expired, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var forged = token("otro-secreto-otro-secreto-otro-secreto-123", "ecosystem", Instant.now().plusSeconds(600), "ana");
        assertThat(call(HttpMethod.GET, "/api/v1/orders", forged, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void checkout_whenRetriedWithSameKey_thenSameOrderAndExactlyOneEventInTheOutbox() {
        var user = newUser();
        carts.put(user, 1, 2);
        var key = UUID.randomUUID().toString();

        var first = checkout(user, key, ADDRESS);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(first.getBody()).contains("\"total\":\"39.98\"").contains("PENDING");
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(orderPlacedEvents(user)).isEqualTo(1));

        var again = checkout(user, key, ADDRESS);
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(again.getHeaders().getFirst("Idempotency-Replayed")).isEqualTo("true");
        assertThat(again.getHeaders().getLocation()).isEqualTo(first.getHeaders().getLocation());
        assertThat(orderPlacedEvents(user)).as("el reintento no publica otro evento").isEqualTo(1);
        assertThat(checkout(user, key, OTHER_ADDRESS).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(call(HttpMethod.GET, "/api/v1/orders", valid(user), null, null).getBody()).contains("\"totalElements\":1");
    }

    @Test
    void checkout_whenKeyMissingInvalidOrCartEmpty_then400Then400Then422() {
        var user = newUser();

        assertThat(call(HttpMethod.POST, "/api/v1/orders", valid(user), null, ADDRESS).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(checkout(user, "no-uuid", ADDRESS).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var empty = checkout(user, UUID.randomUUID().toString(), ADDRESS);
        assertThat(empty.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(empty.getBody()).contains("EMPTY_CART");
    }

    @Test
    void checkout_whenCartServiceIsDown_thenServiceUnavailableAndNoOrderThenWorksOnRetry() {
        var user = newUser();
        carts.put(user, 1, 1);
        carts.down(true);
        var key = UUID.randomUUID().toString();

        var down = checkout(user, key, ADDRESS);
        assertThat(down.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(down.getHeaders().getFirst("Retry-After")).isNotNull();
        assertThat(down.getBody()).contains("BASKET_UNAVAILABLE");
        assertThat(call(HttpMethod.GET, "/api/v1/orders", valid(user), null, null).getBody()).contains("\"totalElements\":0");

        carts.down(false);
        assertThat(checkout(user, key, ADDRESS).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void order_whenRequestedByAnotherUser_thenNotFound() {
        var owner = newUser();
        carts.put(owner, 1, 2);
        var location = checkout(owner, UUID.randomUUID().toString(), ADDRESS).getHeaders().getLocation();

        assertThat(call(HttpMethod.GET, location.getPath(), valid(newUser()), null, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void checkout_whenInvalidAddress_thenValidationErrorWithFields() {
        var user = newUser();
        var invalid = "{\"shippingAddress\":{\"firstName\":\"\",\"lastName\":\"P\",\"emailAddress\":\"x\",\"addressLine\":\"c\"}}";

        var response = checkout(user, UUID.randomUUID().toString(), invalid);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(response.getBody()).contains("VALIDATION_ERROR");
    }

    @SuppressWarnings("unused")
    private static final List<String> UNUSED = List.of();
}
