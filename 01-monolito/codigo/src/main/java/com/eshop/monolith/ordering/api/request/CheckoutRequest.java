package com.eshop.monolith.ordering.api.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(@NotNull @Valid AddressRequest shippingAddress) {}
