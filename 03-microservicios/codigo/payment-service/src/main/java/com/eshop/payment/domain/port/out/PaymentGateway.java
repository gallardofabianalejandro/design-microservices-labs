package com.eshop.payment.domain.port.out;

import com.eshop.payment.domain.model.GatewayResult;
import com.eshop.payment.domain.model.PaymentRequest;

/** Proveedor de pagos externo. */
public interface PaymentGateway {

    GatewayResult charge(PaymentRequest request);
}
