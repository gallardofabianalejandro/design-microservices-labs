package com.eshop.monolith.ordering.domain.model;

import com.eshop.monolith.basket.domain.model.CartItem;
import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.ordering.domain.exception.EmptyCartException;
import com.eshop.monolith.shared.domain.model.Text;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Pedido confirmado: lineas compradas con el precio de ese momento, total, direccion de envio y estado. */
public record Order(
        UUID id,
        String userName,
        List<CartItem> items,
        BigDecimal totalPrice,
        ShippingAddress address,
        Instant createdAt,
        OrderStatus status) {

    public Order {
        Objects.requireNonNull(id, "id es obligatorio");
        userName = Text.required(userName, "userName", 100);
        items = List.copyOf(items);
        Objects.requireNonNull(totalPrice, "totalPrice es obligatorio");
        Objects.requireNonNull(address, "address es obligatorio");
        Objects.requireNonNull(createdAt, "createdAt es obligatorio");
        Objects.requireNonNull(status, "status es obligatorio");
    }

    public static Order place(ShoppingCart cart, ShippingAddress address) {
        if (cart.isEmpty()) {
            throw new EmptyCartException(cart.userName());
        }
        return new Order(
                UUID.randomUUID(),
                cart.userName(),
                cart.items(),
                cart.total(),
                address,
                Instant.now(),
                OrderStatus.PLACED);
    }
}
