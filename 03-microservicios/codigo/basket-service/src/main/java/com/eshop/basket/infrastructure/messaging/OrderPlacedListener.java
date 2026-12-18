package com.eshop.basket.infrastructure.messaging;

import com.nacionservicios.emv.core.idempotency.IdempotencyStore;
import com.nacionservicios.emv.kafka.listener.AbstractJsonKafkaListener;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Vacia el carrito cuando ordering confirma un pedido (broker Kafka). Un reenvio del mismo evento (mismo ce_id) no repite el vaciado. */
@Component
@ConditionalOnProperty(name = "app.messaging.broker", havingValue = "kafka", matchIfMissing = true)
class OrderPlacedListener extends AbstractJsonKafkaListener<OrderPlaced> {

    private final OrderPlacedEffect effect;

    OrderPlacedListener(IdempotencyStore store, OrderPlacedEffect effect, JsonMapper json) {
        super(store, json);
        this.effect = effect;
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
        effect.apply(event);
    }
}
