package com.eshop.monolith.domain.port.out;

import com.eshop.monolith.domain.model.ShoppingCart;
import java.util.Optional;

public interface CartRepository {

    Optional<ShoppingCart> findByUserName(String userName);

    ShoppingCart save(ShoppingCart cart);

    void deleteByUserName(String userName);
}
