package com.eshop.stock.domain.port.out;

import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.model.StockLevel;
import java.util.Optional;
import java.util.UUID;

public interface StockRepository {

    /**
     * Reclama la clave y el pedido y descuenta todas las lineas en una sola transaccion. Si ya existian devuelve la
     * reserva guardada sin descontar; si falta stock lanza OutOfStockException sin dejar nada.
     */
    ReserveOutcome reserve(Reservation candidate);

    void release(UUID orderId);

    void commit(UUID orderId);

    Optional<StockLevel> findStock(long productId);
}
