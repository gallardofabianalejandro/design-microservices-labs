package com.eshop.payment.infrastructure.persistence;

import com.eshop.payment.domain.exception.PaymentNotFoundException;
import com.eshop.payment.domain.model.Payment;
import com.eshop.payment.domain.model.StoredPayment;
import com.eshop.payment.domain.port.out.PaymentRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Cobros en PostgreSQL. */
@Repository
public class JpaPaymentRepositoryAdapter implements PaymentRepository {

    private final PaymentJpaRepository jpa;
    private final Clock clock;

    public JpaPaymentRepositoryAdapter(PaymentJpaRepository jpa, Clock clock) {
        this.jpa = jpa;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Payment save(Payment payment, String idempotencyKey, String requestHash) {
        return jpa.saveAndFlush(PaymentEntity.from(payment, idempotencyKey, requestHash)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StoredPayment> findByIdempotencyKey(String idempotencyKey) {
        return jpa.findByIdempotencyKey(idempotencyKey)
                .map(entity -> new StoredPayment(entity.toDomain(), entity.requestHash()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Payment> findByOrderId(UUID orderId) {
        return jpa.findByOrderId(orderId).map(PaymentEntity::toDomain);
    }

    @Override
    @Transactional
    public Optional<Payment> findByOrderIdForUpdate(UUID orderId) {
        return jpa.findWithLockByOrderId(orderId).map(PaymentEntity::toDomain);
    }

    @Override
    @Transactional
    public Payment updateStatus(Payment payment) {
        var entity = jpa.findById(payment.id()).orElseThrow(() -> new PaymentNotFoundException(payment.orderId()));
        entity.changeStatus(payment.status(), clock.instant());
        return jpa.saveAndFlush(entity).toDomain();
    }
}
