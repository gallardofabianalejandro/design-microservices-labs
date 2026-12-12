package com.eshop.basket.domain.port.in;

import com.eshop.basket.domain.model.ShoppingCart;

public interface GetCartUseCase {

    /** Carrito del usuario; si no tiene uno devuelve un carrito vacio sin guardarlo. */
    ShoppingCart getCart(String userName);
}
