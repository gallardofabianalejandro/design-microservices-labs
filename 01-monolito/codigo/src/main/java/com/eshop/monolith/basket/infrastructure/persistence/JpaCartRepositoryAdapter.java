package com.eshop.monolith.basket.infrastructure.persistence;

import com.eshop.monolith.basket.domain.exception.CartConcurrentModificationException;
import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.basket.domain.port.out.CartRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Carrito por usuario en PostgreSQL con bloqueo optimista: sobrevive a un reinicio y no pierde cambios concurrentes. */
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
        try {
            if (cart.version() == 0) {
                return jpa.saveAndFlush(CartEntity.from(cart)).toDomain();
            }
            var entity = jpa.findById(cart.userName())
                    .filter(existing -> existing.domainVersion() == cart.version())
                    .orElseThrow(() -> new CartConcurrentModificationException(cart.userName()));
            entity.apply(cart);
            return jpa.saveAndFlush(entity).toDomain();
        } catch (ObjectOptimisticLockingFailureException | DataIntegrityViolationException e) {
            throw new CartConcurrentModificationException(cart.userName());
        }
    }

    @Override
    @Transactional
    public void deleteByUserName(String userName) {
        jpa.deleteById(userName);
    }
}
