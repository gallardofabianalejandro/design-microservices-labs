package com.eshop.ordering.infrastructure.payment;

import com.eshop.ordering.domain.exception.PaymentDeclinedException;
import com.eshop.ordering.domain.port.out.PaymentClient;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

/** 402 del proveedor = tarjeta rechazada (negocio); cualquier otro error sale tal cual y la saga lo trata como transitorio. */
@Component
class PaymentHttpAdapter implements PaymentClient {

    private final PaymentApi api;

    PaymentHttpAdapter(PaymentApi api) {
        this.api = api;
    }

    @Override
    public void charge(UUID orderId, BigDecimal amount, String currency, String paymentToken, String idempotencyKey) {
        try {
            api.charge(idempotencyKey, new PaymentApi.ChargePayload(orderId, amount, currency, paymentToken));
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.PAYMENT_REQUIRED)) {
                throw new PaymentDeclinedException("Pago rechazado");
            }
            throw e;
        }
    }

    @Override
    public void refund(UUID orderId) {
        api.refund(orderId);
    }

    @Override
    public void capture(UUID orderId) {
        api.capture(orderId);
    }
}
