package com.eshop.ordering.infrastructure.persistence;

import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.OrderStatus;
import com.eshop.ordering.domain.model.ShippingAddress;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Pedido (tabla shop_order: "order" es palabra reservada en SQL) con sus lineas en order_item. */
@Entity
@Table(schema = "ordering", name = "shop_order")
public class OrderEntity {

    @Id
    private UUID id;

    @Column(name = "user_name", nullable = false, length = 100)
    private String userName;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "email_address", nullable = false, length = 200)
    private String emailAddress;

    @Column(name = "address_line", nullable = false, length = 300)
    private String addressLine;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "rejection_reason", length = 300)
    private @Nullable String rejectionReason;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", length = 64)
    private String requestHash;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "ordering", name = "order_item", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderItemEmbeddable> items = new ArrayList<>();

    protected OrderEntity() {}

    static OrderEntity from(Order order, String idempotencyKey, String requestHash) {
        var entity = new OrderEntity();
        entity.id = order.id();
        entity.userName = order.userName();
        entity.totalPrice = order.totalPrice();
        entity.firstName = order.address().firstName();
        entity.lastName = order.address().lastName();
        entity.emailAddress = order.address().emailAddress();
        entity.addressLine = order.address().addressLine();
        entity.createdAt = order.createdAt();
        entity.status = order.status();
        entity.rejectionReason = order.rejectionReason();
        entity.idempotencyKey = idempotencyKey;
        entity.requestHash = requestHash;
        order.items().stream().map(OrderItemEmbeddable::from).forEach(entity.items::add);
        return entity;
    }

    String requestHash() {
        return requestHash;
    }

    Order toDomain() {
        return new Order(
                id,
                userName,
                items.stream().map(OrderItemEmbeddable::toDomain).toList(),
                totalPrice,
                new ShippingAddress(firstName, lastName, emailAddress, addressLine),
                createdAt,
                status,
                rejectionReason);
    }
}
