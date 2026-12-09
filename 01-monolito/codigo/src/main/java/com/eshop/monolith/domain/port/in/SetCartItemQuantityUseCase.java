package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.ShoppingCart;

public interface SetCartItemQuantityUseCase {

    /** Deja el producto con esa cantidad (lo agrega si no estaba). {@code expectedVersion} es la que leyo el cliente. */
    ShoppingCart setQuantity(String userName, long productId, int quantity, long expectedVersion);
}
