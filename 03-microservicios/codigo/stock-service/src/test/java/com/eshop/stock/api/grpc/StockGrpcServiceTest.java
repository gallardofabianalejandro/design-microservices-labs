package com.eshop.stock.api.grpc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.eshop.contracts.stock.v1.CommitStockRequest;
import com.eshop.contracts.stock.v1.ReleaseStockRequest;
import com.eshop.contracts.stock.v1.ReservationLine;
import com.eshop.contracts.stock.v1.ReservationStatus;
import com.eshop.contracts.stock.v1.ReserveStockRequest;
import com.eshop.contracts.stock.v1.StockServiceGrpc;
import com.eshop.stock.domain.exception.IdempotencyKeyReusedException;
import com.eshop.stock.domain.exception.OutOfStockException;
import com.eshop.stock.domain.exception.StockItemNotFoundException;
import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReservationRequest;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.port.in.CommitReservationUseCase;
import com.eshop.stock.domain.port.in.ReleaseReservationUseCase;
import com.eshop.stock.domain.port.in.ReserveStockUseCase;
import com.nacionservicios.emv.grpc.context.GrpcIdempotency;
import com.nacionservicios.emv.grpc.error.ErrorMappingServerInterceptor;
import com.nacionservicios.emv.grpc.interceptor.IdempotencyKeyServerInterceptor;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.MetadataUtils;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** El adaptador gRPC en proceso, con los interceptores reales de errores e idempotencia y los puertos simulados. */
class StockGrpcServiceTest {

    private final ReserveStockUseCase reserve = mock(ReserveStockUseCase.class);
    private final ReleaseReservationUseCase release = mock(ReleaseReservationUseCase.class);
    private final CommitReservationUseCase commit = mock(CommitReservationUseCase.class);
    private final UUID order = UUID.randomUUID();

    private Server server;
    private ManagedChannel channel;
    private StockServiceGrpc.StockServiceBlockingStub stub;

    @BeforeEach
    void start() throws IOException {
        var name = "stock-unit-" + UUID.randomUUID();
        var service = ServerInterceptors.interceptForward(new StockGrpcService(reserve, release, commit),
                new ErrorMappingServerInterceptor(List.of(new StockGrpcErrorMapping()), "stock-service"),
                new IdempotencyKeyServerInterceptor());
        server = InProcessServerBuilder.forName(name).directExecutor().addService(service).build().start();
        channel = InProcessChannelBuilder.forName(name).directExecutor().build();
        stub = StockServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void stop() {
        channel.shutdownNow();
        server.shutdownNow();
    }

    private StockServiceGrpc.StockServiceBlockingStub withKey(String key) {
        var headers = new Metadata();
        headers.put(GrpcIdempotency.KEY, key);
        return stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers));
    }

    private ReserveStockRequest request(UUID orderId, long product, int quantity) {
        return ReserveStockRequest.newBuilder().setOrderId(orderId.toString())
                .addLines(ReservationLine.newBuilder().setProductId(product).setQuantity(quantity)).build();
    }

    private static String reason(StatusRuntimeException e) {
        var info = java.util.Objects.requireNonNull(StatusProto.fromThrowable(e)).getDetails(0);
        try {
            return info.unpack(com.google.rpc.ErrorInfo.class).getReason();
        } catch (com.google.protobuf.InvalidProtocolBufferException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private Reservation reserved(ReservationRequest r) {
        return Reservation.reserved(r);
    }

    @Test
    void reserveStock_whenCreated_thenReturnsReservationNotReplayedAndPassesTheKey() {
        when(reserve.reserve(any())).thenAnswer(i -> new ReserveOutcome.Created(reserved(i.getArgument(0))));

        var response = withKey("saga-1:reserve").reserveStock(request(order, 5, 3));

        assertThat(response.getOrderId()).isEqualTo(order.toString());
        assertThat(response.getStatus()).isEqualTo(ReservationStatus.RESERVATION_STATUS_RESERVED);
        assertThat(response.getReplayed()).isFalse();
        assertThat(response.getReservationId()).isNotBlank();
        var captor = ArgumentCaptor.forClass(ReservationRequest.class);
        verify(reserve).reserve(captor.capture());
        assertThat(captor.getValue().idempotencyKey()).isEqualTo("saga-1:reserve");
        assertThat(captor.getValue().lines()).extracting("productId", "quantity").containsExactly(
                org.assertj.core.groups.Tuple.tuple(5L, 3));
    }

    @Test
    void reserveStock_whenReplayed_thenFlagsReplayed() {
        when(reserve.reserve(any())).thenAnswer(i -> new ReserveOutcome.Replayed(reserved(i.getArgument(0))));

        assertThat(withKey("k").reserveStock(request(order, 5, 1)).getReplayed()).isTrue();
    }

    @Test
    void reserveStock_whenOutOfStock_thenResourceExhaustedWithOutOfStockReason() {
        when(reserve.reserve(any())).thenThrow(new OutOfStockException(5));

        assertThatThrownBy(() -> withKey("k").reserveStock(request(order, 5, 1)))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.RESOURCE_EXHAUSTED);
                    assertThat(reason(e)).isEqualTo("OUT_OF_STOCK");
                });
    }

    @Test
    void reserveStock_whenKeyReused_thenInvalidArgumentWithReason() {
        when(reserve.reserve(any())).thenThrow(new IdempotencyKeyReusedException("k"));

        assertThatThrownBy(() -> withKey("k").reserveStock(request(order, 5, 1)))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(reason(e)).isEqualTo("IDEMPOTENCY_KEY_REUSED");
                });
    }

    @Test
    void reserveStock_whenNotFound_thenNotFound() {
        when(reserve.reserve(any())).thenThrow(new StockItemNotFoundException(5));

        assertThatThrownBy(() -> withKey("k").reserveStock(request(order, 5, 1)))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND);
                    assertThat(reason(e)).isEqualTo("STOCK_ITEM_NOT_FOUND");
                });
    }

    @Test
    void reserveStock_whenKeyMissing_thenInvalidArgumentAndNothingReserved() {
        assertThatThrownBy(() -> stub.reserveStock(request(order, 5, 1)))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(reason(e)).isEqualTo("IDEMPOTENCY_KEY_REQUIRED");
                });
        verifyNoInteractions(reserve);
    }

    @Test
    void reserveStock_whenRequestIsMalformed_thenInvalidArgumentAndNothingReserved() {
        var tooMany = ReserveStockRequest.newBuilder().setOrderId(order.toString());
        for (int i = 1; i <= StockGrpcService.MAX_LINES + 1; i++) {
            tooMany.addLines(ReservationLine.newBuilder().setProductId(i).setQuantity(1));
        }
        var malformed = List.of(
                request(order, 5, 0),
                request(order, 0, 1),
                request(order, 5, StockGrpcService.MAX_QUANTITY + 1),
                ReserveStockRequest.newBuilder().setOrderId(order.toString()).build(),
                ReserveStockRequest.newBuilder().setOrderId("no-es-uuid")
                        .addLines(ReservationLine.newBuilder().setProductId(1).setQuantity(1)).build(),
                tooMany.build());

        for (var bad : malformed) {
            assertThatThrownBy(() -> withKey("k").reserveStock(bad)).isInstanceOfSatisfying(StatusRuntimeException.class,
                    e -> {
                        assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                        assertThat(reason(e)).isEqualTo("INVALID_REQUEST");
                    });
        }
        verifyNoInteractions(reserve);
    }

    @Test
    void reserveStock_whenRequestIsExactlyAtTheLimits_thenAccepted() {
        when(reserve.reserve(any())).thenAnswer(i -> new ReserveOutcome.Created(reserved(i.getArgument(0))));
        var atLimit = ReserveStockRequest.newBuilder().setOrderId(order.toString());
        for (int i = 1; i <= 100; i++) {
            atLimit.addLines(ReservationLine.newBuilder().setProductId(i).setQuantity(100_000));
        }

        var response = withKey("k").reserveStock(atLimit.build());

        assertThat(response.getStatus()).isEqualTo(ReservationStatus.RESERVATION_STATUS_RESERVED);
        verify(reserve).reserve(any());
    }

    @Test
    void releaseAndCommit_whenValid_thenCallTheSameInputPorts() {
        stub.releaseStock(ReleaseStockRequest.newBuilder().setOrderId(order.toString()).build());
        stub.commitStock(CommitStockRequest.newBuilder().setOrderId(order.toString()).build());

        verify(release).release(order);
        verify(commit).commit(order);
    }

    @Test
    void releaseAndCommit_whenOrderIdIsNotAUuid_thenInvalidArgument() {
        assertThatThrownBy(() -> stub.releaseStock(ReleaseStockRequest.newBuilder().setOrderId("x").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
        assertThatThrownBy(() -> stub.commitStock(CommitStockRequest.newBuilder().setOrderId("x").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
        verifyNoInteractions(release, commit);
    }

    @Test
    void reserveStock_whenUnexpectedFailure_thenInternalWithoutDetail() {
        when(reserve.reserve(any())).thenThrow(new IllegalStateException("secreto interno"));

        assertThatThrownBy(() -> withKey("k").reserveStock(request(order, 5, 1)))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INTERNAL);
                    assertThat(e.getMessage()).doesNotContain("secreto");
                });
    }

    @Test
    void reserveStock_whenTheHandlerIsSlowerThanTheDeadline_thenDeadlineExceeded() {
        var gate = new CountDownLatch(1);
        when(reserve.reserve(any())).thenAnswer(i -> {
            gate.await(5, TimeUnit.SECONDS);
            return new ReserveOutcome.Created(reserved(i.getArgument(0)));
        });
        // El canal del test usa directExecutor: el handler corre en el hilo del cliente, asi que se prueba con un
        // servidor de ejecutor propio.
        var slowName = "stock-slow-" + UUID.randomUUID();
        try (var slowServer = startSlow(slowName)) {
            var slowChannel = InProcessChannelBuilder.forName(slowName).build();
            try {
                var slow = StockServiceGrpc.newBlockingStub(slowChannel).withDeadlineAfter(150, TimeUnit.MILLISECONDS);
                var headers = new Metadata();
                headers.put(GrpcIdempotency.KEY, "k");

                assertThatThrownBy(() -> slow.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers))
                        .reserveStock(request(order, 5, 1)))
                        .isInstanceOfSatisfying(StatusRuntimeException.class,
                                e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED));
            } finally {
                gate.countDown();
                slowChannel.shutdownNow();
            }
        }
    }

    private AutoCloseableServer startSlow(String name) {
        try {
            var service = ServerInterceptors.interceptForward(new StockGrpcService(reserve, release, commit),
                    new ErrorMappingServerInterceptor(List.of(new StockGrpcErrorMapping()), "stock-service"),
                    new IdempotencyKeyServerInterceptor());
            return new AutoCloseableServer(InProcessServerBuilder.forName(name).addService(service).build().start());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private record AutoCloseableServer(Server server) implements AutoCloseable {
        @Override
        public void close() {
            server.shutdownNow();
        }
    }
}
