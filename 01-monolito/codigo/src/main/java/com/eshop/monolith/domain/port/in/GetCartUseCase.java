package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.ShoppingCart;

public interface GetCartUseCase {

    /** Carrito del usuario; si no tiene uno devuelve un carrito vacio sin guardarlo. */
    ShoppingCart getCart(String userName);
}
