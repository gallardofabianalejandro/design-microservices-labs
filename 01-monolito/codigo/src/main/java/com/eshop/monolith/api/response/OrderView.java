package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.Order;
import java.math.BigDecimal;
import java.util.UUID;

/** Pedido para la pantalla. */
public record OrderView(UUID id, String userName, BigDecimal totalPrice, AddressView address) {

    public static OrderView from(Order order) {
        return new OrderView(order.id(), order.userName(), order.totalPrice(), AddressView.from(order.address()));
    }
}
