package com.eshop.monolith.ordering.domain.port.out;

import com.eshop.monolith.ordering.domain.model.IdempotentOrder;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.shared.domain.model.Paged;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    /** Guarda el pedido junto con la Idempotency-Key y la huella de la solicitud que lo creo. */
    Order save(Order order, String idempotencyKey, String requestHash);

    /** Pedidos del usuario, el mas reciente primero. */
    Paged<Order> findByUserName(String userName, int page, int size);

    /** Solo si el pedido es de ese usuario. */
    Optional<Order> findByIdAndUserName(UUID id, String userName);

    Optional<IdempotentOrder> findByIdempotencyKey(String userName, String idempotencyKey);
}
