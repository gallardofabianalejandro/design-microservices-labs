package com.eshop.basket.domain.port.in;

public interface ClearCartUseCase {

    /** Vacia el carrito si sigue en la version que leyo el cliente; si ya no existe, no hace nada. */
    void clearCart(String userName, long expectedVersion);
}
