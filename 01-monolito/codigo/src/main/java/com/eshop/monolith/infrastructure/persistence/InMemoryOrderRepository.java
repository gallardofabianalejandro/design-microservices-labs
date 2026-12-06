package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.port.out.OrderRepository;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryOrderRepository implements OrderRepository {

    private final List<Order> store = new CopyOnWriteArrayList<>();

    @Override
    public Order save(Order order) {
        store.add(order);
        return order;
    }

    @Override
    public List<Order> findByUserName(String userName) {
        return store.stream().filter(order -> order.userName().equals(userName)).toList();
    }
}
