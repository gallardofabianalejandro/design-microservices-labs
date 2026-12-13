package com.eshop.payment.domain.port.out;

import java.util.UUID;

/** Serializa los cobros de una misma clave y pedido; se libera al terminar la transaccion en curso. */
public interface PaymentLock {

    void acquire(String idempotencyKey, UUID orderId);
}
