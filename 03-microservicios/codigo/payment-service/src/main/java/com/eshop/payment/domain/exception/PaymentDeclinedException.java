package com.eshop.payment.domain.exception;

import java.util.UUID;

/** El proveedor rechazo el cobro; el rechazo ya quedo registrado. */
public class PaymentDeclinedException extends RuntimeException {

    public PaymentDeclinedException(UUID orderId) {
        super("El pago del pedido " + orderId + " fue rechazado");
    }
}
