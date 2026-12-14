package com.eshop.stock.api.grpc;

import com.eshop.stock.domain.exception.IdempotencyKeyReusedException;
import com.eshop.stock.domain.exception.OutOfStockException;
import com.eshop.stock.domain.exception.StockItemNotFoundException;
import com.nacionservicios.emv.grpc.error.DomainErrorMapping;
import com.nacionservicios.emv.grpc.error.MappedError;
import io.grpc.Status;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Excepciones de stock a Status + ErrorInfo, con los mismos codigos de negocio que los Problem Details de REST. */
@Component
@ConditionalOnProperty(prefix = "app.infra.grpc", name = "enabled", matchIfMissing = true)
public class StockGrpcErrorMapping implements DomainErrorMapping {

    @Override
    public Optional<MappedError> map(Throwable error) {
        return switch (error) {
            case OutOfStockException e -> Optional.of(new MappedError(Status.Code.RESOURCE_EXHAUSTED, "OUT_OF_STOCK", e.getMessage()));
            case IdempotencyKeyReusedException e ->
                Optional.of(new MappedError(Status.Code.INVALID_ARGUMENT, "IDEMPOTENCY_KEY_REUSED", e.getMessage()));
            case StockItemNotFoundException e ->
                Optional.of(new MappedError(Status.Code.NOT_FOUND, "STOCK_ITEM_NOT_FOUND", e.getMessage()));
            case InvalidGrpcRequestException e ->
                Optional.of(new MappedError(Status.Code.INVALID_ARGUMENT, e.reason(), e.getMessage()));
            default -> Optional.empty();
        };
    }
}
