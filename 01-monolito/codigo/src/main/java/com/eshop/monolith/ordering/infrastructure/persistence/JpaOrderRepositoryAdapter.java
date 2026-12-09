package com.eshop.monolith.ordering.infrastructure.persistence;

import com.eshop.monolith.ordering.domain.model.IdempotentOrder;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.port.out.OrderRepository;
import com.eshop.monolith.shared.domain.model.Paged;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Pedidos en PostgreSQL, el mas reciente primero. */
@Repository
public class JpaOrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository jpa;

    public JpaOrderRepositoryAdapter(OrderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public Order save(Order order, String idempotencyKey, String requestHash) {
        return jpa.saveAndFlush(OrderEntity.from(order, idempotencyKey, requestHash)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Paged<Order> findByUserName(String userName, int page, int size) {
        var result = jpa.findByUserName(
                userName, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
        return new Paged<>(
                result.getContent().stream().map(OrderEntity::toDomain).toList(), page, size, result.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findByIdAndUserName(UUID id, String userName) {
        return jpa.findByIdAndUserName(id, userName).map(OrderEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IdempotentOrder> findByIdempotencyKey(String userName, String idempotencyKey) {
        return jpa.findByUserNameAndIdempotencyKey(userName, idempotencyKey)
                .map(entity -> new IdempotentOrder(entity.toDomain(), entity.requestHash()));
    }
}
