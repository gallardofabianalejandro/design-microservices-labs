package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.ShoppingCart;
import java.math.BigDecimal;
import java.util.List;

/** Carrito para la pantalla. */
public record CartView(String userName, List<CartItemView> items, BigDecimal total) {

    public static CartView from(ShoppingCart cart) {
        return new CartView(cart.userName(), cart.items().stream().map(CartItemView::from).toList(), cart.total());
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }
}
