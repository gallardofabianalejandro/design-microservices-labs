package com.eshop.ordering.domain.port.in;

import com.eshop.ordering.domain.model.CheckoutResult;
import com.eshop.ordering.domain.model.ShippingAddress;

public interface CheckoutUseCase {

    /** Crea el pedido PENDING y arranca su proceso. Idempotente: la misma {@code idempotencyKey} con la misma solicitud devuelve el pedido ya creado. */
    CheckoutResult checkout(String userName, ShippingAddress address, String paymentToken, String idempotencyKey);
}
