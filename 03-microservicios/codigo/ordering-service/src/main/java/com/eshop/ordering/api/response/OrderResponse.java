package com.eshop.ordering.api.response;

import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.api.response.Currencies;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record OrderResponse(
        UUID id,
        List<OrderItemResponse> items,
        String total,
        String currency,
        String status,
        Instant createdAt,
        AddressResponse shippingAddress,
        @Nullable String rejectionReason) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.id(),
                order.items().stream().map(OrderItemResponse::from).toList(),
                order.totalPrice().toPlainString(),
                Currencies.DEFAULT,
                order.status().name(),
                order.createdAt(),
                AddressResponse.from(order.address()),
                order.rejectionReason());
    }
}
