package com.eshop.monolith.ordering.infrastructure.persistence;

import com.eshop.monolith.basket.domain.model.CartItem;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/** Linea de un pedido: copia de lo que habia en el carrito al confirmar (tabla order_item). */
@Embeddable
public class OrderItemEmbeddable {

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

    protected OrderItemEmbeddable() {}

    static OrderItemEmbeddable from(CartItem item) {
        var embeddable = new OrderItemEmbeddable();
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
