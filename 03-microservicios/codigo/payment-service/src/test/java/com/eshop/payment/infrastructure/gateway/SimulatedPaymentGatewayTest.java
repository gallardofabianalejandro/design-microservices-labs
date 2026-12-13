package com.eshop.payment.infrastructure.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.payment.domain.model.GatewayResult;
import com.eshop.payment.domain.model.PaymentRequest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SimulatedPaymentGatewayTest {

    private final SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();

    private static PaymentRequest request(String token) {
        return new PaymentRequest(UUID.randomUUID(), new BigDecimal("10.00"), "USD", token);
    }

    @Test
    void charge_whenTokenIsDeclined_thenDeclined() {
        assertThat(gateway.charge(request("tok_declined"))).isInstanceOf(GatewayResult.Declined.class);
    }

    @Test
    void charge_whenAnyOtherToken_thenApproved() {
        assertThat(gateway.charge(request("tok_visa"))).isInstanceOf(GatewayResult.Approved.class);
        assertThat(gateway.charge(request("tok_whatever"))).isInstanceOf(GatewayResult.Approved.class);
    }

    @Test
    void mask_whenLongToken_thenOnlyTheEndingSurvives() {
        assertThat(SimulatedPaymentGateway.mask("tok_visa_4242424242424242")).isEqualTo("***4242").doesNotContain("visa");
        assertThat(SimulatedPaymentGateway.mask("abc")).isEqualTo("***");
    }
}
