package com.eshop.monolith.ordering.domain.port.out;

/** Compuerta de idempotencia: la primera solicitud con una clave la gana, las demas ven que ya esta tomada. */
public interface IdempotencyGuard {

    /** {@code true} si esta llamada tomo la clave; {@code false} si ya estaba tomada o completada. */
    boolean tryAcquire(String scopedKey);

    void complete(String scopedKey);
}
