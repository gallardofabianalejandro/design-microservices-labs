package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.domain.port.out.CartRepository;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Un carrito por usuario, en memoria: no sobrevive a un reinicio (igual que EF Core InMemory). */
@Repository
public class InMemoryCartRepository implements CartRepository {

    private final Map<String, ShoppingCart> store = new ConcurrentHashMap<>();

    @Override
    public Optional<ShoppingCart> findByUserName(String userName) {
        return Optional.ofNullable(store.get(userName));
    }

    @Override
    public ShoppingCart save(ShoppingCart cart) {
        store.put(cart.userName(), cart);
        return cart;
    }

    @Override
    public void deleteByUserName(String userName) {
        store.remove(userName);
    }
}
