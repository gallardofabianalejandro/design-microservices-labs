package com.eshop.monolith.ordering.api.response;

import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.shared.api.response.Currencies;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        List<OrderItemResponse> items,
        String total,
        String currency,
        String status,
        Instant createdAt,
        AddressResponse shippingAddress) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.id(),
                order.items().stream().map(OrderItemResponse::from).toList(),
                order.totalPrice().toPlainString(),
                Currencies.DEFAULT,
                order.status().name(),
                order.createdAt(),
                AddressResponse.from(order.address()));
    }
}
