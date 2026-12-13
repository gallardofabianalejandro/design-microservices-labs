package com.eshop.payment.domain.port.in;

import com.eshop.payment.domain.model.PaymentOutcome;
import com.eshop.payment.domain.model.PaymentRequest;

public interface CreatePaymentUseCase {

    /** Cobra una sola vez por clave y por pedido; lanza PaymentDeclinedException si el proveedor rechaza. */
    PaymentOutcome create(String idempotencyKey, PaymentRequest request);
}
