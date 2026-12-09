package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.Order;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        List<CartItemResponse> items,
        String total,
        String currency,
        String status,
        Instant createdAt,
        AddressResponse shippingAddress) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.id(),
                order.items().stream().map(CartItemResponse::from).toList(),
                order.totalPrice().toPlainString(),
                ProductResponse.CURRENCY,
                order.status().name(),
                order.createdAt(),
                AddressResponse.from(order.address()));
    }
}
