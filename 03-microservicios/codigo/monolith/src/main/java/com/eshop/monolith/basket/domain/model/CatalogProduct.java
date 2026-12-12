package com.eshop.monolith.basket.domain.model;

import com.eshop.monolith.shared.domain.model.Text;
import java.math.BigDecimal;
import java.util.Objects;

/** Lo que el carrito necesita saber de un producto: lo copia al agregarlo (precio al momento de la compra). */
public record CatalogProduct(long id, String name, BigDecimal price) {

    public CatalogProduct {
        name = Text.required(name, "name", 100);
        Objects.requireNonNull(price, "price es obligatorio");
        if (price.signum() < 0) {
            throw new IllegalArgumentException("price no puede ser negativo");
        }
    }
}
