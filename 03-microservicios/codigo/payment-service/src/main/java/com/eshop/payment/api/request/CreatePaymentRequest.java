package com.eshop.payment.api.request;

import com.eshop.payment.domain.model.PaymentRequest;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** Cuerpo de POST /api/v1/payments. El token no sale en toString. */
public record CreatePaymentRequest(
        @NotNull UUID orderId,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotBlank @Size(max = 200) String paymentToken) {

    public PaymentRequest toDomain() {
        return new PaymentRequest(orderId, amount, currency, paymentToken);
    }

    @Override
    public String toString() {
        return "CreatePaymentRequest[orderId=" + orderId + ", amount=" + amount + ", currency=" + currency + "]";
    }
}
