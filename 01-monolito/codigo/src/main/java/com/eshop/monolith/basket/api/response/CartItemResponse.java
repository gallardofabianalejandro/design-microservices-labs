package com.eshop.monolith.basket.api.response;

import com.eshop.monolith.basket.domain.model.CartItem;

public record CartItemResponse(long productId, String name, String unitPrice, int quantity, String subtotal) {

    public static CartItemResponse from(CartItem item) {
        return new CartItemResponse(
                item.productId(),
                item.productName(),
                item.price().toPlainString(),
                item.quantity(),
                item.total().toPlainString());
    }
}
