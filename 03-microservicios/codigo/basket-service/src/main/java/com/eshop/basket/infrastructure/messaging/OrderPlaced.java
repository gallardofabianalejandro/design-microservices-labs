package com.eshop.basket.infrastructure.messaging;

/** Evento que publica ordering al confirmar un pedido; basket solo necesita a quien vaciarle el carrito y en que version. */
record OrderPlaced(String orderId, String userName, long cartVersion) {
}
