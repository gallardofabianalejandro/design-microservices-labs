package com.eshop.stock.api.grpc;

import com.eshop.contracts.stock.v1.CommitStockRequest;
import com.eshop.contracts.stock.v1.CommitStockResponse;
import com.eshop.contracts.stock.v1.ReleaseStockRequest;
import com.eshop.contracts.stock.v1.ReleaseStockResponse;
import com.eshop.contracts.stock.v1.ReservationStatus;
import com.eshop.contracts.stock.v1.ReserveStockRequest;
import com.eshop.contracts.stock.v1.ReserveStockResponse;
import com.eshop.contracts.stock.v1.StockServiceGrpc;
import com.eshop.stock.domain.model.ReservationLine;
import com.eshop.stock.domain.model.ReservationRequest;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.port.in.CommitReservationUseCase;
import com.eshop.stock.domain.port.in.ReleaseReservationUseCase;
import com.eshop.stock.domain.port.in.ReserveStockUseCase;
import com.nacionservicios.emv.grpc.context.GrpcCallerContext;
import io.grpc.stub.StreamObserver;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Adaptador gRPC de las mismas reservas que expone REST: llama a los mismos puertos de entrada. Los errores de
 * dominio los traduce el interceptor de errores del starter.
 */
@Service
@ConditionalOnProperty(name = {"app.infra.grpc.enabled", "spring.grpc.server.enabled"}, havingValue = "true", matchIfMissing = true)
public class StockGrpcService extends StockServiceGrpc.StockServiceImplBase {

    static final int MAX_LINES = 100;
    static final int MAX_QUANTITY = 100_000;

    private final ReserveStockUseCase reserve;
    private final ReleaseReservationUseCase release;
    private final CommitReservationUseCase commit;

    public StockGrpcService(ReserveStockUseCase reserve, ReleaseReservationUseCase release,
            CommitReservationUseCase commit) {
        this.reserve = reserve;
        this.release = release;
        this.commit = commit;
    }

    @Override
    public void reserveStock(ReserveStockRequest request, StreamObserver<ReserveStockResponse> observer) {
        var key = GrpcCallerContext.idempotencyKey().orElseThrow(
                () -> new InvalidGrpcRequestException("IDEMPOTENCY_KEY_REQUIRED", "Falta la metadata idempotency-key"));
        var outcome = reserve.reserve(toDomain(request, key));
        var reservation = outcome.reservation();
        observer.onNext(ReserveStockResponse.newBuilder()
                .setReservationId(reservation.id().toString())
                .setOrderId(reservation.orderId().toString())
                .setStatus(ReservationStatus.valueOf("RESERVATION_STATUS_" + reservation.status().name()))
                .setReplayed(outcome instanceof ReserveOutcome.Replayed)
                .build());
        observer.onCompleted();
    }

    @Override
    public void releaseStock(ReleaseStockRequest request, StreamObserver<ReleaseStockResponse> observer) {
        release.release(orderId(request.getOrderId()));
        observer.onNext(ReleaseStockResponse.getDefaultInstance());
        observer.onCompleted();
    }

    @Override
    public void commitStock(CommitStockRequest request, StreamObserver<CommitStockResponse> observer) {
        commit.commit(orderId(request.getOrderId()));
        observer.onNext(CommitStockResponse.getDefaultInstance());
        observer.onCompleted();
    }

    private static ReservationRequest toDomain(ReserveStockRequest request, String key) {
        if (request.getLinesCount() > MAX_LINES) {
            throw invalid("lines no puede tener mas de " + MAX_LINES + " elementos");
        }
        for (var line : request.getLinesList()) {
            if (line.getQuantity() > MAX_QUANTITY) {
                throw invalid("quantity no puede superar " + MAX_QUANTITY);
            }
        }
        try {
            var lines = request.getLinesList().stream()
                    .map(l -> new ReservationLine(l.getProductId(), l.getQuantity()))
                    .toList();
            return new ReservationRequest(orderId(request.getOrderId()), key, lines);
        } catch (IllegalArgumentException e) {
            throw invalid(java.util.Objects.requireNonNullElse(e.getMessage(), "pedido invalido"));
        }
    }

    private static UUID orderId(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw invalid("order_id debe ser un UUID");
        }
    }

    private static InvalidGrpcRequestException invalid(String message) {
        return new InvalidGrpcRequestException("INVALID_REQUEST", message);
    }
}
