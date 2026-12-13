package com.eshop.ordering.domain.port.out;

import java.math.BigDecimal;
import java.util.UUID;

/** Cobros en otro servicio. Todas las operaciones son idempotentes. */
public interface PaymentClient {

    /** @throws com.eshop.ordering.domain.exception.PaymentDeclinedException si el proveedor rechaza el cobro */
    void charge(UUID orderId, BigDecimal amount, String currency, String paymentToken, String idempotencyKey);

    void refund(UUID orderId);

    void capture(UUID orderId);
}
