package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.Order;
import java.util.List;

public interface ListOrdersUseCase {

    List<Order> listOrders(String userName);
}
