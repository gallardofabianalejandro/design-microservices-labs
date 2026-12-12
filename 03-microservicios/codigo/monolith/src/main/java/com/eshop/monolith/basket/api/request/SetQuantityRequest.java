package com.eshop.monolith.basket.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SetQuantityRequest(@Min(1) @Max(99) int quantity) {}
