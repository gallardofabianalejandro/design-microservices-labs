package com.eshop.monolith.domain.model;

import com.eshop.monolith.domain.exception.EmptyCartException;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** Pedido confirmado. Como en el curso solo guarda el total y los datos de envio, no las lineas compradas. */
public record Order(UUID id, String userName, BigDecimal totalPrice, ShippingAddress address) {

    public Order {
        Objects.requireNonNull(id, "id es obligatorio");
        userName = Text.required(userName, "userName", 100);
        Objects.requireNonNull(totalPrice, "totalPrice es obligatorio");
        Objects.requireNonNull(address, "address es obligatorio");
    }

    public static Order place(ShoppingCart cart, ShippingAddress address) {
        if (cart.isEmpty()) {
            throw new EmptyCartException(cart.userName());
        }
        return new Order(UUID.randomUUID(), cart.userName(), cart.total(), address);
    }
}
