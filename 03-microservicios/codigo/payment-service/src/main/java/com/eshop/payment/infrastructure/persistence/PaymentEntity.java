package com.eshop.payment.infrastructure.persistence;

import com.eshop.payment.domain.model.Payment;
import com.eshop.payment.domain.model.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Cobro de un pedido: unico por pedido y por Idempotency-Key. */
@Entity
@Table(schema = "payment", name = "payments")
public class PaymentEntity {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
    private String requestHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PaymentEntity() {}

    static PaymentEntity from(Payment payment, String idempotencyKey, String requestHash) {
        var entity = new PaymentEntity();
        entity.id = payment.id();
        entity.orderId = payment.orderId();
        entity.amount = payment.amount();
        entity.currency = payment.currency();
        entity.status = payment.status();
        entity.idempotencyKey = idempotencyKey;
        entity.requestHash = requestHash;
        entity.createdAt = payment.createdAt();
        entity.updatedAt = payment.createdAt();
        return entity;
    }

    String requestHash() {
        return requestHash;
    }

    void changeStatus(PaymentStatus next, Instant now) {
        this.status = next;
        this.updatedAt = now;
    }

    Payment toDomain() {
        return new Payment(id, orderId, amount, currency, status, createdAt);
    }
}
