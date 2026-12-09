package com.eshop.monolith.basket.domain.port.in;

/** Vacia el carrito de un usuario. Se une a la transaccion de quien lo llama (el checkout). */
public interface ClearCartUseCase {

    void clearCart(String userName);
}
