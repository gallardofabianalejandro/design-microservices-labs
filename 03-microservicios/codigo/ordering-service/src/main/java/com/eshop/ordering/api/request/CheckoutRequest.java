package com.eshop.ordering.api.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Medio de pago opcional (token del proveedor); sin el se usa el de prueba del proveedor simulado. */
public record CheckoutRequest(@NotNull @Valid AddressRequest shippingAddress, @Nullable @Size(min = 1, max = 100) String paymentToken) {

    public static final String DEFAULT_PAYMENT_TOKEN = "tok_visa";

    public String paymentTokenOrDefault() {
        return paymentToken == null ? DEFAULT_PAYMENT_TOKEN : paymentToken;
    }
}
