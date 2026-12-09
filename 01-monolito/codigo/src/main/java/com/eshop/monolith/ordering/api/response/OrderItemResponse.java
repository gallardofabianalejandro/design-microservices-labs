package com.eshop.monolith.ordering.api.response;

import com.eshop.monolith.basket.domain.model.CartItem;

public record OrderItemResponse(long productId, String name, String unitPrice, int quantity, String subtotal) {

    public static OrderItemResponse from(CartItem item) {
        return new OrderItemResponse(
                item.productId(),
                item.productName(),
                item.price().toPlainString(),
                item.quantity(),
                item.total().toPlainString());
    }
}
