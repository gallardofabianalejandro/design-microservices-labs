package com.eshop.monolith.catalog.api.response;

import com.eshop.monolith.catalog.domain.model.Product;
import com.eshop.monolith.shared.api.response.Currencies;

public record ProductResponse(long id, String name, String description, String price, String currency, String imageUrl) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.id(),
                product.name(),
                product.description(),
                product.price().toPlainString(),
                Currencies.DEFAULT,
                product.imageUrl());
    }
}
