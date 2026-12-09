package com.eshop.monolith.ordering.domain.model;

/** Pedido ya creado con una Idempotency-Key, junto con la huella del pedido original para detectar reuso de la clave. */
public record IdempotentOrder(Order order, String requestHash) {}
