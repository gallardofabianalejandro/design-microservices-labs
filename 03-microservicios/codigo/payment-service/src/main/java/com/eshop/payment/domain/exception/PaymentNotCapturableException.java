package com.eshop.payment.domain.exception;

import com.eshop.payment.domain.model.PaymentStatus;
import java.util.UUID;

/** El cobro no esta en un estado desde el que pueda capturarse. */
public class PaymentNotCapturableException extends RuntimeException {

    public PaymentNotCapturableException(UUID orderId, PaymentStatus status) {
        super("El pago del pedido " + orderId + " esta " + status + " y no puede capturarse");
    }
}
