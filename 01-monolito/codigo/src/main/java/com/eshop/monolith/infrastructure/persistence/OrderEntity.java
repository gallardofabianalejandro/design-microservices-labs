package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.model.ShippingAddress;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Pedido confirmado (tabla shop_order: "order" es palabra reservada en SQL). */
@Entity
@Table(name = "shop_order")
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

    protected OrderEntity() {}

    static OrderEntity from(Order order) {
        var entity = new OrderEntity();
        entity.id = order.id();
        entity.userName = order.userName();
        entity.totalPrice = order.totalPrice();
        entity.firstName = order.address().firstName();
        entity.lastName = order.address().lastName();
        entity.emailAddress = order.address().emailAddress();
        entity.addressLine = order.address().addressLine();
        entity.createdAt = Instant.now();
        return entity;
    }

    Order toDomain() {
        return new Order(id, userName, totalPrice, new ShippingAddress(firstName, lastName, emailAddress, addressLine));
    }
}
