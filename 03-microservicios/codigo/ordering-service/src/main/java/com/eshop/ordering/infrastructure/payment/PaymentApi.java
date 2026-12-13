package com.eshop.ordering.infrastructure.payment;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/** Contrato HTTP de payment-service que consume la saga del checkout. */
@HttpExchange("/api/v1/payments")
interface PaymentApi {

    @PostExchange
    void charge(@RequestHeader("Idempotency-Key") String idempotencyKey, @RequestBody ChargePayload body);

    @PostExchange("/{orderId}/refund")
    void refund(@PathVariable UUID orderId);

    @PostExchange("/{orderId}/capture")
    void capture(@PathVariable UUID orderId);

    record ChargePayload(UUID orderId, BigDecimal amount, String currency, String paymentToken) {
    }
}
