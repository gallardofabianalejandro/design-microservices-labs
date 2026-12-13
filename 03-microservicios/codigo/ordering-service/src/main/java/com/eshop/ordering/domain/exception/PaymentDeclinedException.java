package com.eshop.ordering.domain.exception;

/** El proveedor de pagos rechazo el cobro: fallo de negocio, no se reintenta. */
public class PaymentDeclinedException extends RuntimeException {

    public PaymentDeclinedException(String message) {
        super(message);
    }
}
