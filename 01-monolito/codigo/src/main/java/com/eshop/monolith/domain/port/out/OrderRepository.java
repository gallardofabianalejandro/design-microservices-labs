package com.eshop.monolith.domain.port.out;

import com.eshop.monolith.domain.model.Order;
import java.util.List;

public interface OrderRepository {

    Order save(Order order);

    List<Order> findByUserName(String userName);
}
