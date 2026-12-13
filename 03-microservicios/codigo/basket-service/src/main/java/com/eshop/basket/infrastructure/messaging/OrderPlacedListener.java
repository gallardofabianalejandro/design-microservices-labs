package com.eshop.basket.infrastructure.messaging;

import com.eshop.basket.domain.exception.CartVersionMismatchException;
import com.eshop.basket.domain.port.in.ClearCartUseCase;
import com.nacionservicios.emv.core.idempotency.IdempotencyStore;
import com.nacionservicios.emv.kafka.listener.AbstractJsonKafkaListener;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Vacia el carrito cuando ordering confirma un pedido. Si el usuario ya cambio el carrito (otra version), se conserva el
 * nuevo. Un reenvio del mismo evento (mismo ce_id) no repite el vaciado.
 */
@Component
class OrderPlacedListener extends AbstractJsonKafkaListener<OrderPlacedListener.OrderPlaced> {

    private final ClearCartUseCase clearCart;

    OrderPlacedListener(IdempotencyStore store, ClearCartUseCase clearCart, JsonMapper json) {
        super(store, json);
        this.clearCart = clearCart;
    }

    @KafkaListener(topics = "orders.placed.v1", groupId = "${spring.application.name}")
    public void listen(ConsumerRecord<String, String> record) {
        onMessage(record);
    }

    @Override
    protected Class<OrderPlaced> payloadType() {
        return OrderPlaced.class;
    }

    @Override
    protected void handle(OrderPlaced event, ConsumerRecord<?, ?> record) {
        try {
            clearCart.clearCart(event.userName(), event.cartVersion());
        } catch (CartVersionMismatchException e) {
            log.info("El carrito de {} cambio despues del pedido {}; se conserva", event.userName(), event.orderId());
        }
    }

    record OrderPlaced(String orderId, String userName, long cartVersion) {
    }
}
