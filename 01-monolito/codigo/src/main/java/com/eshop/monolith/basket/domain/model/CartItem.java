package com.eshop.monolith.basket.domain.model;

import com.eshop.monolith.shared.domain.model.Text;
import java.math.BigDecimal;
import java.util.Objects;

/** Linea del carrito. El precio y el nombre se copian del producto al agregarlo (precio al momento de la compra). */
public record CartItem(long productId, String productName, BigDecimal price, String color, int quantity) {

    public CartItem {
        productName = Text.required(productName, "productName", 100);
        color = Text.required(color, "color", 30);
        Objects.requireNonNull(price, "price es obligatorio");
        if (price.signum() < 0) {
            throw new IllegalArgumentException("price no puede ser negativo");
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity debe ser al menos 1");
        }
    }

    public BigDecimal total() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }

    CartItem withQuantity(int newQuantity) {
        return new CartItem(productId, productName, price, color, newQuantity);
    }
}
