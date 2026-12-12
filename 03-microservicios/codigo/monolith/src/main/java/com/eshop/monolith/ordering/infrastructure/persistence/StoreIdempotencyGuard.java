package com.eshop.monolith.ordering.infrastructure.persistence;

import com.eshop.monolith.ordering.domain.port.out.IdempotencyGuard;
import com.nacionservicios.emv.core.idempotency.IdempotencyStore;
import com.nacionservicios.emv.persistence.idempotency.JdbcIdempotencyStore;
import java.time.Duration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Compuerta de idempotencia sobre el JdbcIdempotencyStore del starter persistence (tabla idempotency_keys), que corre
 * en la misma transaccion que el pedido porque JdbcTemplate comparte la conexion de la transaccion JPA. Se instancia
 * aca porque la autoconfiguracion del starter pierde contra el store en memoria del core y la clave no sobreviviria a
 * un reinicio ni se compartiria entre replicas.
 */
@Component
public class StoreIdempotencyGuard implements IdempotencyGuard {

    private static final Duration IN_PROGRESS_TTL = Duration.ofMinutes(5);

    private final IdempotencyStore store;

    public StoreIdempotencyGuard(JdbcTemplate jdbcTemplate) {
        this.store = new JdbcIdempotencyStore(jdbcTemplate);
    }

    @Override
    public boolean tryAcquire(String scopedKey) {
        return store.tryAcquire(scopedKey, IN_PROGRESS_TTL);
    }

    @Override
    public void complete(String scopedKey) {
        store.markCompleted(scopedKey);
    }
}
