package com.eshop.ordering.domain.model;

import com.eshop.ordering.domain.exception.EmptyCartException;
import com.eshop.ordering.domain.model.Text;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Pedido confirmado: lineas compradas con el precio de ese momento, total, direccion de envio y estado. */
public record Order(
        UUID id,
        String userName,
        List<OrderLine> items,
        BigDecimal totalPrice,
        ShippingAddress address,
        Instant createdAt,
        OrderStatus status,
        @Nullable String rejectionReason) {

    public Order {
        Objects.requireNonNull(id, "id es obligatorio");
        userName = Text.required(userName, "userName", 100);
        items = List.copyOf(items);
        Objects.requireNonNull(totalPrice, "totalPrice es obligatorio");
        Objects.requireNonNull(address, "address es obligatorio");
        Objects.requireNonNull(createdAt, "createdAt es obligatorio");
        Objects.requireNonNull(status, "status es obligatorio");
    }

    public Order(UUID id, String userName, List<OrderLine> items, BigDecimal totalPrice, ShippingAddress address,
            Instant createdAt, OrderStatus status) {
        this(id, userName, items, totalPrice, address, createdAt, status, null);
    }

    public static Order place(String userName, CartSnapshot cart, ShippingAddress address) {
        if (cart.isEmpty()) {
            throw new EmptyCartException(userName);
        }
        return new Order(
                UUID.randomUUID(),
                userName,
                cart.lines(),
                cart.total(),
                address,
                Instant.now(),
                OrderStatus.PENDING);
    }

    public boolean isPending() {
        return status == OrderStatus.PENDING;
    }

    public Order confirmed() {
        return withStatus(OrderStatus.CONFIRMED, null);
    }

    public Order rejected(String reason) {
        return withStatus(OrderStatus.REJECTED, reason);
    }

    private Order withStatus(OrderStatus next, @Nullable String reason) {
        if (!isPending()) {
            throw new IllegalStateException("El pedido " + id + " ya esta " + status);
        }
        return new Order(id, userName, items, totalPrice, address, createdAt, next, reason);
    }
}
