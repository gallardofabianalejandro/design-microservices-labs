package com.eshop.basket.infrastructure.messaging;

import com.eshop.basket.domain.exception.CartVersionMismatchException;
import com.eshop.basket.domain.port.in.ClearCartUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Lo que hace basket con un pedido confirmado, igual para cualquier broker. Si el usuario ya cambio el carrito, se conserva el nuevo. */
@Component
class OrderPlacedEffect {

    private static final Logger LOG = LoggerFactory.getLogger(OrderPlacedEffect.class);

    private final ClearCartUseCase clearCart;

    OrderPlacedEffect(ClearCartUseCase clearCart) {
        this.clearCart = clearCart;
    }

    void apply(OrderPlaced event) {
        try {
            clearCart.clearCart(event.userName(), event.cartVersion());
        } catch (CartVersionMismatchException e) {
            LOG.info("El carrito de {} cambio despues del pedido {}; se conserva", event.userName(), event.orderId());
        }
    }
}
