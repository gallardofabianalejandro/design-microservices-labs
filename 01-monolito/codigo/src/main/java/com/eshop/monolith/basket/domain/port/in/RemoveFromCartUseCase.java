package com.eshop.monolith.basket.domain.port.in;

import com.eshop.monolith.basket.domain.model.ShoppingCart;

public interface RemoveFromCartUseCase {

    ShoppingCart removeFromCart(String userName, long productId, long expectedVersion);
}
