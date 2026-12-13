package com.eshop.payment.domain.port.in;

import java.util.UUID;

public interface RefundPaymentUseCase {

    /** Sin efecto si ya esta reembolsado, fue declinado o no existe. */
    void refund(UUID orderId);
}
