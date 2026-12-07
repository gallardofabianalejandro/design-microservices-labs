package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.CartItem;
import java.math.BigDecimal;

/** Linea del carrito para la pantalla, con su total ya calculado por el dominio. */
public record CartItemView(long productId, String productName, BigDecimal price, int quantity, BigDecimal total) {

    public static CartItemView from(CartItem item) {
        return new CartItemView(item.productId(), item.productName(), item.price(), item.quantity(), item.total());
    }
}
