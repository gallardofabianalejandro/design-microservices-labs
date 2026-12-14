package com.eshop.ordering.infrastructure.stock.grpc;

import com.eshop.contracts.stock.v1.CommitStockRequest;
import com.eshop.contracts.stock.v1.ReleaseStockRequest;
import com.eshop.contracts.stock.v1.ReservationLine;
import com.eshop.contracts.stock.v1.ReserveStockRequest;
import com.eshop.contracts.stock.v1.StockServiceGrpc;
import com.eshop.ordering.domain.exception.OutOfStockException;
import com.eshop.ordering.domain.model.StockLine;
import com.eshop.ordering.domain.port.out.StockClient;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.rpc.ErrorInfo;
import com.nacionservicios.emv.grpc.client.GrpcChannelRegistry;
import com.nacionservicios.emv.grpc.context.GrpcIdempotency;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.MetadataUtils;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * RESOURCE_EXHAUSTED con ErrorInfo.reason=OUT_OF_STOCK = sin stock (negocio); cualquier otro error sale tal cual
 * (StatusRuntimeException) y la saga lo trata como transitorio, igual que con REST.
 */
@Component
@ConditionalOnProperty(prefix = "app.clients.stock", name = "transport", havingValue = "grpc")
class StockGrpcAdapter implements StockClient {

    static final String CHANNEL = "stock";
    static final String OUT_OF_STOCK = "OUT_OF_STOCK";

    private final StockServiceGrpc.StockServiceBlockingStub stub;

    StockGrpcAdapter(GrpcChannelRegistry registry) {
        this.stub = StockServiceGrpc.newBlockingStub(registry.channel(CHANNEL));
    }

    @Override
    public void reserve(UUID orderId, List<StockLine> lines, String idempotencyKey) {
        var request = ReserveStockRequest.newBuilder().setOrderId(orderId.toString());
        lines.forEach(l -> request.addLines(
                ReservationLine.newBuilder().setProductId(l.productId()).setQuantity(l.quantity())));
        var headers = new Metadata();
        headers.put(GrpcIdempotency.KEY, idempotencyKey);
        try {
            stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers)).reserveStock(request.build());
        } catch (StatusRuntimeException e) {
            if (isOutOfStock(e)) {
                throw new OutOfStockException("Sin stock suficiente para el pedido");
            }
            throw e;
        }
    }

    @Override
    public void release(UUID orderId) {
        stub.releaseStock(ReleaseStockRequest.newBuilder().setOrderId(orderId.toString()).build());
    }

    @Override
    public void commit(UUID orderId) {
        stub.commitStock(CommitStockRequest.newBuilder().setOrderId(orderId.toString()).build());
    }

    private static boolean isOutOfStock(StatusRuntimeException e) {
        if (e.getStatus().getCode() != Status.Code.RESOURCE_EXHAUSTED) {
            return false;
        }
        var status = StatusProto.fromThrowable(e);
        if (status == null) {
            return false;
        }
        for (var detail : status.getDetailsList()) {
            try {
                if (detail.is(ErrorInfo.class) && OUT_OF_STOCK.equals(detail.unpack(ErrorInfo.class).getReason())) {
                    return true;
                }
            } catch (InvalidProtocolBufferException ex) {
                return false;
            }
        }
        return false;
    }
}
