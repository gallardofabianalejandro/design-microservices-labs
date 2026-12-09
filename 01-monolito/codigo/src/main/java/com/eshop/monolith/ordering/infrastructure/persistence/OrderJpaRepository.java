package com.eshop.monolith.ordering.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

    Page<OrderEntity> findByUserName(String userName, Pageable pageable);

    Optional<OrderEntity> findByIdAndUserName(UUID id, String userName);

    Optional<OrderEntity> findByUserNameAndIdempotencyKey(String userName, String idempotencyKey);
}
