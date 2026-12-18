package com.eshop.basket.infrastructure.messaging;

import com.nacionservicios.emv.persistence.inbox.InboxExecutor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Vacia el carrito cuando ordering confirma un pedido (broker RabbitMQ). La marca de "evento ya procesado" y el vaciado van
 * en una sola transaccion (Inbox): un reenvio no lo repite y una caida entre el commit y el ACK solo reentrega un
 * evento ya marcado. Si el cuerpo no se puede leer lanza, y tras los reintentos el mensaje va a la cola de muertos.
 */
@Component
@ConditionalOnProperty(name = "app.messaging.broker", havingValue = "rabbit")
class OrderPlacedRabbitListener {

    private static final String CONSUMER = "basket-service";

    private final InboxExecutor inbox;
    private final OrderPlacedEffect effect;
    private final JsonMapper json;

    OrderPlacedRabbitListener(InboxExecutor inbox, OrderPlacedEffect effect, JsonMapper json) {
        this.inbox = inbox;
        this.effect = effect;
        this.json = json;
    }

    @RabbitListener(queues = OrderEventsRabbitConfig.QUEUE)
    void onMessage(Message message) {
        var props = message.getMessageProperties();
        Object ceId = props.getHeader("ce_id");
        String eventId = ceId != null ? ceId.toString() : props.getMessageId();
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("Mensaje sin id de evento (ce_id ni message-id)");
        }
        OrderPlaced event = json.readValue(message.getBody(), OrderPlaced.class);
        inbox.process(new InboxExecutor.EventKey(CONSUMER, OrderEventsRabbitConfig.EXCHANGE, eventId), () -> effect.apply(event));
    }
}
