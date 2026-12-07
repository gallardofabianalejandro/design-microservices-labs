package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.Product;
import java.math.BigDecimal;

/** Producto tal como lo ve la pantalla: la plantilla no recibe el objeto de dominio. */
public record ProductView(long id, String name, String description, BigDecimal price, String imageUrl) {

    public static ProductView from(Product product) {
        return new ProductView(product.id(), product.name(), product.description(), product.price(), product.imageUrl());
    }
}
