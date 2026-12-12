package com.eshop.ordering.domain.port.in;

import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.Paged;

public interface ListOrdersUseCase {

    /** Pedidos del usuario, el mas reciente primero. */
    Paged<Order> listOrders(String userName, int page, int size);
}
