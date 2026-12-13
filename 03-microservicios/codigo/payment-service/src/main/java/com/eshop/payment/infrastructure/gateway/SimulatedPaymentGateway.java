package com.eshop.payment.infrastructure.gateway;

import com.eshop.payment.domain.model.GatewayResult;
import com.eshop.payment.domain.model.PaymentRequest;
import com.eshop.payment.domain.port.out.PaymentGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Proveedor simulado y sin red: solo el token tok_declined se rechaza; cualquier otro se aprueba. */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    static final String DECLINED_TOKEN = "tok_declined";

    private static final Logger LOG = LoggerFactory.getLogger(SimulatedPaymentGateway.class);

    @Override
    public GatewayResult charge(PaymentRequest request) {
        var declined = DECLINED_TOKEN.equals(request.paymentToken());
        LOG.info("Cobro simulado del pedido {} con token {}: {}", request.orderId(), mask(request.paymentToken()),
                declined ? "rechazado" : "aprobado");
        return declined ? new GatewayResult.Declined("card_declined") : new GatewayResult.Approved();
    }

    /** Deja a lo sumo los ultimos 4 caracteres, y ninguno si el token es corto. */
    static String mask(String token) {
        return token.length() > 8 ? "***" + token.substring(token.length() - 4) : "***";
    }
}
