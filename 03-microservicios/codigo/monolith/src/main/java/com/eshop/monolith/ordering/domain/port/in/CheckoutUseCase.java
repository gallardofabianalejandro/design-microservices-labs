package com.eshop.monolith.ordering.domain.port.in;

import com.eshop.monolith.ordering.domain.model.CheckoutResult;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;

public interface CheckoutUseCase {

    /** Idempotente: la misma {@code idempotencyKey} con la misma direccion devuelve el pedido ya creado. */
    CheckoutResult checkout(String userName, ShippingAddress address, String idempotencyKey);
}
