package com.eshop.ordering.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.eshop.ordering.domain.model.OrderStatus;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

    Page<OrderEntity> findByUserName(String userName, Pageable pageable);

    Optional<OrderEntity> findByIdAndUserName(UUID id, String userName);

    Optional<OrderEntity> findByUserNameAndIdempotencyKey(String userName, String idempotencyKey);

    @Modifying
    @Query("update OrderEntity o set o.status = :status, o.rejectionReason = :reason where o.id = :id")
    int updateStatus(@Param("id") UUID id, @Param("status") OrderStatus status, @Param("reason") @Nullable String reason);
}
