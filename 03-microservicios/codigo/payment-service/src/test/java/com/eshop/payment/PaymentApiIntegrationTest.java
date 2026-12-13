package com.eshop.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.eshop.payment.domain.port.out.PaymentGateway;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.client.RestClient;

/** El servicio entero (base real + seguridad real): JWT de servicio con scope internal, idempotencia y concurrencia. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class PaymentApiIntegrationTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";

    private final RestClient client;
    private final JdbcTemplate jdbc;

    @MockitoSpyBean
    private PaymentGateway gateway;

    @Autowired
    PaymentApiIntegrationTest(@LocalServerPort int port, JdbcTemplate jdbc) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
        this.jdbc = jdbc;
    }

    private static String token(String secret, Instant expires, String scope) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder()
                .issuer("ecosystem")
                .subject(scope == null ? "ana" : "ordering-service")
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
        return token(SECRET, Instant.now().plusSeconds(600), "internal");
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

    private static String body(UUID orderId, String amount, String token) {
        return "{\"orderId\":\"" + orderId + "\",\"amount\":" + amount + ",\"currency\":\"USD\",\"paymentToken\":\"" + token + "\"}";
    }

    private ResponseEntity<String> pay(UUID orderId, String key, String amount, String token) {
        return call(HttpMethod.POST, "/api/v1/payments", internal(), key, body(orderId, amount, token));
    }

    private ResponseEntity<String> post(String path) {
        return call(HttpMethod.POST, path, internal(), null, null);
    }

    private static String idOf(String json) {
        return json.replaceAll(".*\"paymentId\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void security_whenNoTokenExpiredForgedOrWithoutInternalScope_then401Or403() {
        var uri = "/api/v1/payments/" + UUID.randomUUID();

        assertThat(call(HttpMethod.GET, uri, null, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var expired = token(SECRET, Instant.now().minusSeconds(60), "internal");
        assertThat(call(HttpMethod.GET, uri, expired, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var forged = token("otro-secreto-otro-secreto-otro-secreto-123", Instant.now().plusSeconds(600), "internal");
        assertThat(call(HttpMethod.GET, uri, forged, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var user = token(SECRET, Instant.now().plusSeconds(600), null);
        assertThat(call(HttpMethod.GET, uri, user, null, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        var otherScope = token(SECRET, Instant.now().plusSeconds(600), "read");
        assertThat(call(HttpMethod.POST, "/api/v1/payments/" + UUID.randomUUID() + "/refund", otherScope, null, null)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void health_whenNoToken_thenUp() {
        assertThat(call(HttpMethod.GET, "/actuator/health/readiness", null, null, null).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void create_whenRetriedWithSameKey_thenSamePaymentWithoutChargingAgain() {
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();
        clearInvocations(gateway);

        var first = pay(order, key, "10.50", "tok_visa");
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(first.getBody()).contains("\"status\":\"AUTHORIZED\"").contains("\"orderId\":\"" + order + "\"").contains("10.50");

        var again = pay(order, key, "10.50", "tok_visa");
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(idOf(again.getBody())).isEqualTo(idOf(first.getBody()));

        var otherKey = pay(order, UUID.randomUUID().toString(), "10.50", "tok_visa");
        assertThat(otherKey.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(idOf(otherKey.getBody())).isEqualTo(idOf(first.getBody()));
        verify(gateway, times(1)).charge(any());
    }

    @Test
    void create_whenSameKeyWithAnotherBody_thenUnprocessableKeyReused() {
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();
        pay(order, key, "10.00", "tok_visa");

        var reused = pay(order, key, "11.00", "tok_visa");

        assertThat(reused.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(reused.getBody()).contains("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    void create_whenTokenIsDeclined_then402AndTheRetryDoesNotCallTheProviderAgain() {
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();
        clearInvocations(gateway);

        var first = pay(order, key, "10.00", "tok_declined");
        var again = pay(order, key, "10.00", "tok_declined");

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.PAYMENT_REQUIRED);
        assertThat(first.getBody()).contains("PAYMENT_DECLINED");
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.PAYMENT_REQUIRED);
        verify(gateway, times(1)).charge(any());
        assertThat(call(HttpMethod.GET, "/api/v1/payments/" + order, internal(), null, null).getBody()).contains("DECLINED");
    }

    @Test
    void create_whenInvalidInput_then400() {
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();

        assertThat(pay(order, key, "10.00", "").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(pay(order, key, "0", "tok_visa").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(pay(order, key, "1.005", "tok_visa").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.POST, "/api/v1/payments", internal(), null, body(order, "1.00", "tok_visa")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.POST, "/api/v1/payments", internal(), key, "{\"orderId\":\"x\"}").getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void lifecycle_whenCapturedThenRefundedRepeatedly_thenIdempotentAndCaptureAfterRefundConflicts() {
        var order = UUID.randomUUID();
        pay(order, UUID.randomUUID().toString(), "5.00", "tok_visa");
        var base = "/api/v1/payments/" + order;

        assertThat(post(base + "/capture").getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(post(base + "/capture").getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, base, internal(), null, null).getBody()).contains("CAPTURED");

        assertThat(post(base + "/refund").getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(post(base + "/refund").getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, base, internal(), null, null).getBody()).contains("REFUNDED");

        var conflict = post(base + "/capture");
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflict.getBody()).contains("PAYMENT_NOT_CAPTURABLE");
    }

    @Test
    void refund_whenOrderHasNoPayment_then204AndGetAndCaptureAre404() {
        var base = "/api/v1/payments/" + UUID.randomUUID();

        assertThat(post(base + "/refund").getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, base, internal(), null, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(post(base + "/capture").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void create_whenManyThreadsUseTheSameKey_thenASingleChargeAndAllGetTheSamePayment() throws Exception {
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();
        var threads = 24;
        clearInvocations(gateway);
        var start = new CountDownLatch(1);
        var results = new ArrayList<java.util.concurrent.Future<ResponseEntity<String>>>();
        try (var pool = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return pay(order, key, "99.99", "tok_visa");
                }));
            }
            start.countDown();
            var created = 0;
            var ids = new java.util.HashSet<String>();
            for (var result : results) {
                var response = result.get();
                assertThat(response.getStatusCode()).isIn(HttpStatus.CREATED, HttpStatus.OK);
                created += response.getStatusCode() == HttpStatus.CREATED ? 1 : 0;
                ids.add(idOf(response.getBody()));
            }
            assertThat(created).isEqualTo(1);
            assertThat(ids).hasSize(1);
        }
        verify(gateway, times(1)).charge(any());
        assertThat(jdbc.queryForObject("select count(*) from payment.payments where order_id = ?", Integer.class, order))
                .isEqualTo(1);
    }

    @Test
    void create_whenManyThreadsUseDifferentKeysForTheSameOrder_thenASingleCharge() throws Exception {
        var order = UUID.randomUUID();
        var threads = 16;
        clearInvocations(gateway);
        var start = new CountDownLatch(1);
        var results = new ArrayList<java.util.concurrent.Future<ResponseEntity<String>>>();
        try (var pool = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return pay(order, UUID.randomUUID().toString(), "20.00", "tok_visa");
                }));
            }
            start.countDown();
            for (var result : results) {
                assertThat(result.get().getStatusCode()).isIn(HttpStatus.CREATED, HttpStatus.OK);
            }
        }
        verify(gateway, times(1)).charge(any());
        assertThat(jdbc.queryForObject("select count(*) from payment.payments where order_id = ?", Integer.class, order))
                .isEqualTo(1);
    }
}
