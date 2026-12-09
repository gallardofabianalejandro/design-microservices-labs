package com.eshop.monolith.catalog.domain.model;

import com.eshop.monolith.shared.domain.model.Text;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Producto del catalogo. Record inmutable: las invariantes se validan en el constructor compacto. */
public record Product(long id, String name, String description, BigDecimal price, String imageUrl)
        implements Serializable {

    public Product {
        name = Text.required(name, "name", 100);
        description = Text.required(description, "description", 500);
        imageUrl = Text.required(imageUrl, "imageUrl", 200);
        Objects.requireNonNull(price, "price es obligatorio");
        if (price.signum() < 0) {
            throw new IllegalArgumentException("price no puede ser negativo");
        }
        price = price.setScale(2, RoundingMode.HALF_UP);
    }
}
