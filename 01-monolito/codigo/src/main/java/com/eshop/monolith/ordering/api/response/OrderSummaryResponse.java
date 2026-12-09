package com.eshop.monolith.ordering.api.response;

import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.shared.api.response.Currencies;
import java.time.Instant;
import java.util.UUID;

public record OrderSummaryResponse(UUID id, String total, String currency, String status, Instant createdAt) {

    public static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(
                order.id(),
                order.totalPrice().toPlainString(),
                Currencies.DEFAULT,
                order.status().name(),
                order.createdAt());
    }
}
