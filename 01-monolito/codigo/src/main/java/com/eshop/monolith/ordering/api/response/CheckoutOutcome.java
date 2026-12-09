package com.eshop.monolith.ordering.api.response;

import com.eshop.monolith.ordering.domain.model.CheckoutResult;

/** Pedido confirmado y si es el de un reintento con la misma Idempotency-Key (200 en vez de 201). */
public record CheckoutOutcome(OrderResponse order, boolean replayed) {

    public static CheckoutOutcome from(CheckoutResult result) {
        return new CheckoutOutcome(OrderResponse.from(result.order()), result.replayed());
    }
}
