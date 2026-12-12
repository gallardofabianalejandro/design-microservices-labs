package com.eshop.basket.domain.port.in;

import com.eshop.basket.domain.model.ShoppingCart;

public interface RemoveFromCartUseCase {

    ShoppingCart removeFromCart(String userName, long productId, long expectedVersion);
}
