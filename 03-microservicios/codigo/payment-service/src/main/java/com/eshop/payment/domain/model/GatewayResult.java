package com.eshop.payment.domain.model;

/** Respuesta del proveedor de pagos. */
public sealed interface GatewayResult {

    record Approved() implements GatewayResult {}

    record Declined(String reason) implements GatewayResult {}
}
