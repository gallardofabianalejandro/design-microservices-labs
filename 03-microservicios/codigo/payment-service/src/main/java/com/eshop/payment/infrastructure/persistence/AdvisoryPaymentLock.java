package com.eshop.payment.infrastructure.persistence;

import com.eshop.payment.domain.port.out.PaymentLock;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Advisory lock de PostgreSQL atado a la transaccion: sirve entre replicas y se libera solo al commit o rollback.
 * Siempre se toma primero el de la clave y despues el del pedido, para que dos cobros no se bloqueen entre si.
 */
@Component
public class AdvisoryPaymentLock implements PaymentLock {

    private static final String LOCK = "select pg_advisory_xact_lock(hashtextextended(?, 0))";

    private final JdbcTemplate jdbc;

    public AdvisoryPaymentLock(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void acquire(String idempotencyKey, UUID orderId) {
        jdbc.queryForList(LOCK, "payment-key:" + idempotencyKey);
        jdbc.queryForList(LOCK, "payment-order:" + orderId);
    }
}
