package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.ShoppingCart;

public interface RemoveFromCartUseCase {

    ShoppingCart removeFromCart(String userName, long productId, long expectedVersion);
}
