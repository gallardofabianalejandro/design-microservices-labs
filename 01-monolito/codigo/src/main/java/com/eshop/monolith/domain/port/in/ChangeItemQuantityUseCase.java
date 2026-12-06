package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.ShoppingCart;

public interface ChangeItemQuantityUseCase {

    ShoppingCart changeQuantity(String userName, long productId, int quantity);
}
