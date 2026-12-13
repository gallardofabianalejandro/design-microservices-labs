package com.eshop.ordering.domain.port.out;

import com.eshop.ordering.domain.model.IdempotentOrder;
import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.Paged;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    /** Guarda el pedido junto con la Idempotency-Key y la huella de la solicitud que lo creo. */
    Order save(Order order, String idempotencyKey, String requestHash);

    /** Pedidos del usuario, el mas reciente primero. */
    Paged<Order> findByUserName(String userName, int page, int size);

    /** Solo si el pedido es de ese usuario. */
    Optional<Order> findByIdAndUserName(UUID id, String userName);

    Optional<Order> findById(UUID id);

    /** Cambia el estado del pedido (y el motivo si fue rechazado). */
    void updateStatus(UUID id, com.eshop.ordering.domain.model.OrderStatus status, @org.jspecify.annotations.Nullable String reason);

    Optional<IdempotentOrder> findByIdempotencyKey(String userName, String idempotencyKey);
}
