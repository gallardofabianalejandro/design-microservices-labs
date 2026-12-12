package com.eshop.ordering.domain.port.in;

import com.eshop.ordering.domain.model.CheckoutResult;
import com.eshop.ordering.domain.model.ShippingAddress;

public interface CheckoutUseCase {

    /** Idempotente: la misma {@code idempotencyKey} con la misma direccion devuelve el pedido ya creado. */
    CheckoutResult checkout(String userName, ShippingAddress address, String idempotencyKey);
}
