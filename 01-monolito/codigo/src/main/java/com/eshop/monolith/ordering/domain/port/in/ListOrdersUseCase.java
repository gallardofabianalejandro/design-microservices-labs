package com.eshop.monolith.ordering.domain.port.in;

import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.shared.domain.model.Paged;

public interface ListOrdersUseCase {

    /** Pedidos del usuario, el mas reciente primero. */
    Paged<Order> listOrders(String userName, int page, int size);
}
