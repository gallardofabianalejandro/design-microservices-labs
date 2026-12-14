package com.eshop.stock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.contracts.stock.v1.CommitStockRequest;
import com.eshop.contracts.stock.v1.ReleaseStockRequest;
import com.eshop.contracts.stock.v1.ReservationLine;
import com.eshop.contracts.stock.v1.ReservationStatus;
import com.eshop.contracts.stock.v1.ReserveStockRequest;
import com.eshop.contracts.stock.v1.StockServiceGrpc;
import com.nacionservicios.emv.grpc.context.GrpcIdempotency;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.MetadataUtils;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionOperations;

/** El servidor gRPC real (interceptores del starter, base real) llamado por el canal en proceso. */
@SpringBootTest
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class StockGrpcIntegrationTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";
    private static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static long nextProduct = 9000;
    private static ManagedChannel channel;

    private final JdbcTemplate jdbc;
    private final TransactionOperations tx;

    @Autowired
    StockGrpcIntegrationTest(JdbcTemplate jdbc, TransactionOperations tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    @BeforeAll
    static void connect() {
        channel = InProcessChannelBuilder.forName("stock-test").build();
    }

    @AfterAll
    static void disconnect() {
        channel.shutdownNow();
    }

    private static String token(String secret, Instant expires, String scope) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder().issuer("ecosystem").subject("ordering-service")
                .issuedAt(expires.minusSeconds(900)).expiresAt(expires);
        if (scope != null) {
            claims.claim("scope", scope);
        }
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    private static StockServiceGrpc.StockServiceBlockingStub stub(String bearer, String key) {
        var headers = new Metadata();
        if (bearer != null) {
            headers.put(AUTHORIZATION, "Bearer " + bearer);
        }
        if (key != null) {
            headers.put(GrpcIdempotency.KEY, key);
        }
        return StockServiceGrpc.newBlockingStub(channel).withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers));
    }

    private static StockServiceGrpc.StockServiceBlockingStub internal(String key) {
        return stub(token(SECRET, Instant.now().plusSeconds(600), "internal"), key);
    }

    private synchronized long product(int stock) {
        var id = nextProduct++;
        tx.executeWithoutResult(s -> jdbc.update("insert into stock.stock_items (product_id, available) values (?, ?)", id, stock));
        return id;
    }

    private int available(long product) {
        return jdbc.queryForObject("select available from stock.stock_items where product_id = ?", Integer.class, product);
    }

    private static ReserveStockRequest reserveRequest(UUID order, long product, int quantity) {
        return ReserveStockRequest.newBuilder().setOrderId(order.toString())
                .addLines(ReservationLine.newBuilder().setProductId(product).setQuantity(quantity)).build();
    }

    private static Status.Code code(Runnable call) {
        try {
            call.run();
        } catch (StatusRuntimeException e) {
            return e.getStatus().getCode();
        }
        throw new AssertionError("la llamada no fallo");
    }

    @Test
    void reserveReleaseCommit_whenInternalToken_thenSameEffectsAsRest() {
        var p = product(10);
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();

        var reserved = internal(key + ":reserve").reserveStock(reserveRequest(order, p, 4));
        assertThat(reserved.getStatus()).isEqualTo(ReservationStatus.RESERVATION_STATUS_RESERVED);
        assertThat(reserved.getReplayed()).isFalse();
        assertThat(available(p)).isEqualTo(6);

        internal(null).releaseStock(ReleaseStockRequest.newBuilder().setOrderId(order.toString()).build());
        internal(null).releaseStock(ReleaseStockRequest.newBuilder().setOrderId(order.toString()).build());
        assertThat(available(p)).as("el stock vuelve una sola vez").isEqualTo(10);

        var other = UUID.randomUUID();
        internal(key + "2:reserve").reserveStock(reserveRequest(other, p, 3));
        internal(null).commitStock(CommitStockRequest.newBuilder().setOrderId(other.toString()).build());
        internal(null).commitStock(CommitStockRequest.newBuilder().setOrderId(other.toString()).build());
        assertThat(available(p)).as("confirmar no devuelve el stock").isEqualTo(7);
    }

    @Test
    void reserveStock_whenSameKeyRepeated_thenReplayedAndStockDiscountedOnce() {
        var p = product(10);
        var order = UUID.randomUUID();
        var key = UUID.randomUUID().toString();

        var first = internal(key).reserveStock(reserveRequest(order, p, 3));
        var again = internal(key).reserveStock(reserveRequest(order, p, 3));

        assertThat(again.getReplayed()).isTrue();
        assertThat(again.getReservationId()).isEqualTo(first.getReservationId());
        assertThat(available(p)).isEqualTo(7);
    }

    @Test
    void reserveStock_whenKeyReusedWithAnotherOrder_thenInvalidArgument() {
        var p = product(10);
        var key = UUID.randomUUID().toString();
        internal(key).reserveStock(reserveRequest(UUID.randomUUID(), p, 1));

        assertThat(code(() -> internal(key).reserveStock(reserveRequest(UUID.randomUUID(), p, 1))))
                .isEqualTo(Status.Code.INVALID_ARGUMENT);
        assertThat(available(p)).isEqualTo(9);
    }

    @Test
    void reserveStock_whenOutOfStock_thenResourceExhaustedWithErrorInfoAndNothingDiscounted() throws Exception {
        var p = product(2);

        StatusRuntimeException failure = null;
        try {
            internal("k-oos").reserveStock(reserveRequest(UUID.randomUUID(), p, 3));
        } catch (StatusRuntimeException e) {
            failure = e;
        }

        assertThat(failure).isNotNull();
        assertThat(failure.getStatus().getCode()).isEqualTo(Status.Code.RESOURCE_EXHAUSTED);
        var rpc = StatusProto.fromThrowable(failure);
        assertThat(rpc).isNotNull();
        var info = rpc.getDetails(0).unpack(com.google.rpc.ErrorInfo.class);
        assertThat(info.getReason()).isEqualTo("OUT_OF_STOCK");
        assertThat(info.getDomain()).isEqualTo("stock-service");
        assertThat(available(p)).isEqualTo(2);
    }

    @Test
    void anyMethod_whenNoTokenExpiredOrForged_thenUnauthenticated() {
        var request = reserveRequest(UUID.randomUUID(), 1, 1);
        var expired = token(SECRET, Instant.now().minusSeconds(60), "internal");
        var forged = token("otro-secreto-otro-secreto-otro-secreto-123", Instant.now().plusSeconds(600), "internal");

        for (var bearer : new String[] {null, expired, forged}) {
            assertThat(code(() -> stub(bearer, "k").reserveStock(request))).isEqualTo(Status.Code.UNAUTHENTICATED);
            assertThat(code(() -> stub(bearer, null)
                    .releaseStock(ReleaseStockRequest.newBuilder().setOrderId(UUID.randomUUID().toString()).build())))
                    .isEqualTo(Status.Code.UNAUTHENTICATED);
        }
    }

    @Test
    void anyMethod_whenTokenWithoutInternalScope_thenPermissionDeniedAndNothingReserved() {
        var p = product(5);
        var order = UUID.randomUUID().toString();
        var user = token(SECRET, Instant.now().plusSeconds(600), null);
        var other = token(SECRET, Instant.now().plusSeconds(600), "read write");

        for (var bearer : new String[] {user, other}) {
            assertThat(code(() -> stub(bearer, "k").reserveStock(reserveRequest(UUID.randomUUID(), p, 1))))
                    .isEqualTo(Status.Code.PERMISSION_DENIED);
            assertThat(code(() -> stub(bearer, null).releaseStock(ReleaseStockRequest.newBuilder().setOrderId(order).build())))
                    .isEqualTo(Status.Code.PERMISSION_DENIED);
            assertThat(code(() -> stub(bearer, null).commitStock(CommitStockRequest.newBuilder().setOrderId(order).build())))
                    .isEqualTo(Status.Code.PERMISSION_DENIED);
        }
        assertThat(available(p)).isEqualTo(5);
    }

    @Test
    void reserveStock_whenDeadlineAlreadyExpired_thenDeadlineExceededAndNothingReserved() {
        var p = product(5);

        assertThatThrownBy(() -> internal("k-dl").withDeadlineAfter(0, TimeUnit.MILLISECONDS)
                .reserveStock(reserveRequest(UUID.randomUUID(), p, 1)))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED));
        assertThat(available(p)).isEqualTo(5);
    }
}
