package com.eshop.payment.domain.model;

import com.eshop.payment.domain.exception.PaymentNotCapturableException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Cobro de un pedido; las transiciones devuelven una copia y son idempotentes. */
public record Payment(UUID id, UUID orderId, BigDecimal amount, String currency, PaymentStatus status, Instant createdAt) {

    public static Payment authorized(PaymentRequest request, Instant now) {
        return from(request, PaymentStatus.AUTHORIZED, now);
    }

    public static Payment declined(PaymentRequest request, Instant now) {
        return from(request, PaymentStatus.DECLINED, now);
    }

    private static Payment from(PaymentRequest request, PaymentStatus status, Instant now) {
        return new Payment(UUID.randomUUID(), request.orderId(), request.amount(), request.currency(), status, now);
    }

    public Payment capture() {
        return switch (status) {
            case AUTHORIZED -> withStatus(PaymentStatus.CAPTURED);
            case CAPTURED -> this;
            case REFUNDED, DECLINED -> throw new PaymentNotCapturableException(orderId, status);
        };
    }

    public Payment refund() {
        return switch (status) {
            case AUTHORIZED, CAPTURED -> withStatus(PaymentStatus.REFUNDED);
            case REFUNDED, DECLINED -> this;
        };
    }

    private Payment withStatus(PaymentStatus next) {
        return new Payment(id, orderId, amount, currency, next, createdAt);
    }
}
