package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.ShoppingCart;

public interface AddToCartUseCase {

    ShoppingCart addToCart(String userName, long productId);
}
