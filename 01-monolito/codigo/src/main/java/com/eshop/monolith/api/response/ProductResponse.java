package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.Product;

public record ProductResponse(long id, String name, String description, String price, String currency, String imageUrl) {

    public static final String CURRENCY = "USD";

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.id(),
                product.name(),
                product.description(),
                product.price().toPlainString(),
                CURRENCY,
                product.imageUrl());
    }
}
