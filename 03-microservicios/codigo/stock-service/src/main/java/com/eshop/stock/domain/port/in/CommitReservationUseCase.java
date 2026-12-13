package com.eshop.stock.domain.port.in;

import java.util.UUID;

public interface CommitReservationUseCase {

    /** Pasa RESERVED a COMMITTED; en cualquier otro caso no hace nada. */
    void commit(UUID orderId);
}
