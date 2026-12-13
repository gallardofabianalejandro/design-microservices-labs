package com.eshop.payment.domain.port.out;

import com.eshop.payment.domain.model.Payment;
import com.eshop.payment.domain.model.StoredPayment;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {

    Payment save(Payment payment, String idempotencyKey, String requestHash);

    Optional<StoredPayment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByOrderId(UUID orderId);

    /** Lee con bloqueo de escritura para que captura y reembolso no se pisen. */
    Optional<Payment> findByOrderIdForUpdate(UUID orderId);

    Payment updateStatus(Payment payment);
}
