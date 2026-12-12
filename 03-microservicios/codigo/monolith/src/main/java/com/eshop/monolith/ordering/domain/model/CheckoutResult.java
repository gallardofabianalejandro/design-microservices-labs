package com.eshop.monolith.ordering.domain.model;

/** Resultado del checkout: la orden y si es la de un reintento con la misma Idempotency-Key. */
public record CheckoutResult(Order order, boolean replayed) {}
