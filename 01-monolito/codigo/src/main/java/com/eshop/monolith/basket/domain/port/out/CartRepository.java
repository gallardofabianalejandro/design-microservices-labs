package com.eshop.monolith.basket.domain.port.out;

import com.eshop.monolith.basket.domain.model.ShoppingCart;
import java.util.Optional;

public interface CartRepository {

    Optional<ShoppingCart> findByUserName(String userName);

    /**
     * Guarda el carrito con bloqueo optimista y devuelve la version nueva. Lanza
     * CartConcurrentModificationException si otro proceso lo modifico desde que se leyo.
     */
    ShoppingCart save(ShoppingCart cart);

    void deleteByUserName(String userName);
}
