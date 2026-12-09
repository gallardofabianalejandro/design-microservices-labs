package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.port.out.OrderRepository;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Pedidos en PostgreSQL, del mas antiguo al mas nuevo. */
@Repository
public class JpaOrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository jpa;

    public JpaOrderRepositoryAdapter(OrderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public Order save(Order order) {
        return jpa.saveAndFlush(OrderEntity.from(order)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findByUserName(String userName) {
        return jpa.findByUserNameOrderByCreatedAtAsc(userName).stream()
                .map(OrderEntity::toDomain)
                .toList();
    }
}
