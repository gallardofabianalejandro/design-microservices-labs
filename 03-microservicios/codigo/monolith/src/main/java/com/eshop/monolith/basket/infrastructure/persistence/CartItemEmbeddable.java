package com.eshop.monolith.basket.infrastructure.persistence;

import com.eshop.monolith.basket.domain.model.CartItem;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/** Linea del carrito dentro de la coleccion de CartEntity (tabla cart_item). */
@Embeddable
public class CartItemEmbeddable {

    @Column(name = "product_id", nullable = false)
    private long productId;

    @Column(name = "product_name", nullable = false, length = 100)
    private String productName;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 30)
    private String color;

    @Column(nullable = false)
    private int quantity;

    protected CartItemEmbeddable() {}

    static CartItemEmbeddable from(CartItem item) {
        var embeddable = new CartItemEmbeddable();
        embeddable.productId = item.productId();
        embeddable.productName = item.productName();
        embeddable.price = item.price();
        embeddable.color = item.color();
        embeddable.quantity = item.quantity();
        return embeddable;
    }

    CartItem toDomain() {
        return new CartItem(productId, productName, price, color, quantity);
    }
}
