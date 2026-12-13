package com.eshop.stock.domain.port.in;

import java.util.UUID;

public interface ReleaseReservationUseCase {

    /** Devuelve el stock una sola vez; si ya estaba liberada, comprometida o no existe, no hace nada. */
    void release(UUID orderId);
}
