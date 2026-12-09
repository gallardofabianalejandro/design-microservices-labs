package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.domain.port.out.CartRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Carrito por usuario en PostgreSQL: sobrevive a un reinicio del servidor. */
@Repository
public class JpaCartRepositoryAdapter implements CartRepository {

    private final CartJpaRepository jpa;

    public JpaCartRepositoryAdapter(CartJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShoppingCart> findByUserName(String userName) {
        return jpa.findById(userName).map(CartEntity::toDomain);
    }

    @Override
    @Transactional
    public ShoppingCart save(ShoppingCart cart) {
        var entity = jpa.findById(cart.userName())
                .map(existing -> {
                    existing.apply(cart);
                    return existing;
                })
                .orElseGet(() -> CartEntity.from(cart));
        return jpa.saveAndFlush(entity).toDomain();
    }

    @Override
    @Transactional
    public void deleteByUserName(String userName) {
        jpa.deleteById(userName);
    }
}
