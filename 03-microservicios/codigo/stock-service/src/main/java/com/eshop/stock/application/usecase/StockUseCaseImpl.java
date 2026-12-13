package com.eshop.stock.application.usecase;

import com.eshop.stock.domain.exception.IdempotencyKeyReusedException;
import com.eshop.stock.domain.exception.StockItemNotFoundException;
import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReservationRequest;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.model.StockLevel;
import com.eshop.stock.domain.port.in.CommitReservationUseCase;
import com.eshop.stock.domain.port.in.GetStockUseCase;
import com.eshop.stock.domain.port.in.ReleaseReservationUseCase;
import com.eshop.stock.domain.port.in.ReserveStockUseCase;
import com.eshop.stock.domain.port.out.StockRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Reservas de stock por pedido. La atomicidad y la idempotencia las da el repositorio en una sola transaccion. */
@Service
public class StockUseCaseImpl
        implements ReserveStockUseCase, ReleaseReservationUseCase, CommitReservationUseCase, GetStockUseCase {

    private final StockRepository repository;

    public StockUseCaseImpl(StockRepository repository) {
        this.repository = repository;
    }

    @Override
    public ReserveOutcome reserve(ReservationRequest request) {
        var outcome = repository.reserve(Reservation.reserved(request));
        if (outcome instanceof ReserveOutcome.Replayed replayed && keyReused(replayed.reservation(), request)) {
            throw new IdempotencyKeyReusedException(request.idempotencyKey());
        }
        return outcome;
    }

    @Override
    public void release(UUID orderId) {
        repository.release(orderId);
    }

    @Override
    public void commit(UUID orderId) {
        repository.commit(orderId);
    }

    @Override
    public StockLevel get(long productId) {
        return repository.findStock(productId).orElseThrow(() -> new StockItemNotFoundException(productId));
    }

    private static boolean keyReused(Reservation stored, ReservationRequest request) {
        return stored.idempotencyKey().equals(request.idempotencyKey())
                && !stored.requestHash().equals(request.fingerprint());
    }
}
