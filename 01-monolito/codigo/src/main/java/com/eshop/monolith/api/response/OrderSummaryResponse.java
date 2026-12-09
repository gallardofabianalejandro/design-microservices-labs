package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.Order;
import java.time.Instant;
import java.util.UUID;

public record OrderSummaryResponse(UUID id, String total, String currency, String status, Instant createdAt) {

    public static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(
                order.id(),
                order.totalPrice().toPlainString(),
                ProductResponse.CURRENCY,
                order.status().name(),
                order.createdAt());
    }
}
