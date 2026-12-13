package com.eshop.payment.api.response;

import com.eshop.payment.domain.model.Payment;
import com.eshop.payment.domain.model.PaymentStatus;
import java.math.BigDecimal;
import java.util.UUID;

public record PaymentResponse(UUID paymentId, UUID orderId, PaymentStatus status, BigDecimal amount, String currency) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.id(), payment.orderId(), payment.status(), payment.amount().setScale(2), payment.currency());
    }
}
