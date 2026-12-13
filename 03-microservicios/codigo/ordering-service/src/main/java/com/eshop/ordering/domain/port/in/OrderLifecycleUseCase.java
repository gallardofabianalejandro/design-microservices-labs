package com.eshop.ordering.domain.port.in;

import java.util.UUID;

/** Cierre del pedido por el proceso del checkout. Idempotente: repetirlo sobre un pedido ya cerrado no hace nada. */
public interface OrderLifecycleUseCase {

    /** Confirma el pedido y avisa OrderPlaced; {@code cartVersion} es la del carrito con que se armo. */
    void confirm(UUID orderId, long cartVersion);

    void reject(UUID orderId, String reason);
}
