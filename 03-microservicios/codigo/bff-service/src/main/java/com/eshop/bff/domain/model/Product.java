package com.eshop.bff.domain.model;

import org.jspecify.annotations.Nullable;

public record Product(long id, String name, @Nullable String description, String price, String currency,
        @Nullable String imageUrl) {
}
