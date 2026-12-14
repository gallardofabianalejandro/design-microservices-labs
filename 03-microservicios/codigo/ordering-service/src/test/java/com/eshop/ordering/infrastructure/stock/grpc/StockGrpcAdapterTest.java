package com.eshop.ordering.infrastructure.stock.grpc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.ordering.FakeGrpcStockServer;
import com.eshop.ordering.domain.exception.OutOfStockException;
import com.eshop.ordering.domain.model.StockLine;
import com.eshop.ordering.infrastructure.serviceauth.ServiceAuthProperties;
import com.eshop.ordering.infrastructure.serviceauth.ServiceTokenInterceptor;
import com.nacionservicios.emv.grpc.client.GrpcChannelRegistry;
import com.nacionservicios.emv.grpc.client.GrpcClientProperties;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** El adaptador contra un stock-service gRPC simulado: sin stock es negocio, el resto es transitorio, siempre con token de servicio y deadline. */
class StockGrpcAdapterTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";

    private FakeGrpcStockServer server;
    private GrpcChannelRegistry registry;

    @BeforeEach
    void start() {
        server = FakeGrpcStockServer.start();
        var channel = new GrpcClientProperties.Channel(server.address(), true, Duration.ofMillis(500), null);
        var props = new ServiceAuthProperties(SECRET, "ecosystem", "eshop-api", "ordering-service", Duration.ofSeconds(60));
        var token = new ServiceTokenInterceptor(props, Clock.systemUTC());
        registry = new GrpcChannelRegistry(new GrpcClientProperties(true, Duration.ofSeconds(2), Map.of("stock", channel)),
                token::token);
    }

    @AfterEach
    void stop() {
        registry.destroy();
        server.close();
    }

    private StockGrpcAdapter adapter() {
        return new StockGrpcAdapter(registry);
    }

    @Test
    void reserveReleaseCommit_whenOk_thenCallsTheRightMethodsWithKeyAndServiceToken() {
        var id = UUID.randomUUID();

        adapter().reserve(id, List.of(new StockLine(1, 2)), "saga:reserve");
        adapter().release(id);
        adapter().commit(id);

        assertThat(server.calls).containsExactly("reserve:" + id, "release:" + id, "commit:" + id);
        assertThat(server.metadata).containsExactly("ReserveStock auth=true key=saga:reserve",
                "ReleaseStock auth=true key=null", "CommitStock auth=true key=null");
    }

    @Test
    void reserve_whenOutOfStock_thenOutOfStockException() {
        server.outOfStock = true;

        assertThatThrownBy(() -> adapter().reserve(UUID.randomUUID(), List.of(new StockLine(1, 2)), "k"))
                .isInstanceOf(OutOfStockException.class)
                .hasMessageContaining("Sin stock");
    }

    @Test
    void reserve_whenUnavailable_thenTheGrpcErrorIsPropagatedAsTransient() {
        server.failNextReserves.set(1);

        assertThatThrownBy(() -> adapter().reserve(UUID.randomUUID(), List.of(new StockLine(1, 2)), "k"))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE));
    }

    @Test
    void reserve_whenStockIsSlowerThanTheChannelDeadline_thenDeadlineExceededIsPropagatedAsTransient() {
        var gate = new CountDownLatch(1);
        server.gate = gate;
        try {
            assertThatThrownBy(() -> adapter().reserve(UUID.randomUUID(), List.of(new StockLine(1, 2)), "k"))
                    .isInstanceOfSatisfying(StatusRuntimeException.class,
                            e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.DEADLINE_EXCEEDED));
        } finally {
            gate.countDown();
        }
    }

    @Test
    void reserve_whenStockServiceIsDown_thenUnavailableIsPropagatedAsTransient() {
        server.close();

        assertThatThrownBy(() -> adapter().reserve(UUID.randomUUID(), List.of(new StockLine(1, 2)), "k"))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isIn(Status.Code.UNAVAILABLE, Status.Code.DEADLINE_EXCEEDED));
    }

    @Test
    void releaseAndCommit_whenStockFails_thenTheGrpcErrorIsPropagated() {
        server.close();

        assertThatThrownBy(() -> adapter().release(UUID.randomUUID())).isInstanceOf(StatusRuntimeException.class);
        assertThatThrownBy(() -> adapter().commit(UUID.randomUUID())).isInstanceOf(StatusRuntimeException.class);
    }
}
