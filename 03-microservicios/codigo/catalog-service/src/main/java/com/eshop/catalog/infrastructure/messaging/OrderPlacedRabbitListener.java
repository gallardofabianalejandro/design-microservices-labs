package com.eshop.catalog.infrastructure.messaging;

import com.eshop.catalog.domain.model.SoldLine;
import com.eshop.catalog.domain.port.in.RecordSaleUseCase;
import com.nacionservicios.emv.persistence.inbox.InboxExecutor;
import java.util.List;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Suma al ranking de ventas las unidades de cada pedido confirmado. Marca (Inbox) y suma van en una transaccion: un
 * reenvio no cuenta dos veces. Un cuerpo ilegible o una cantidad invalida lanzan, y tras los reintentos el mensaje va a
 * la cola de muertos sin dejar marca.
 */
@Component
@ConditionalOnProperty(name = "app.messaging.broker", havingValue = "rabbit")
class OrderPlacedRabbitListener {

    private static final String CONSUMER = "catalog-service";

    private final InboxExecutor inbox;
    private final RecordSaleUseCase recordSale;
    private final JsonMapper json;

    OrderPlacedRabbitListener(InboxExecutor inbox, RecordSaleUseCase recordSale, JsonMapper json) {
        this.inbox = inbox;
        this.recordSale = recordSale;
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
        List<SoldLine> lines = event.items().stream().map(i -> new SoldLine(i.productId(), i.quantity())).toList();
        inbox.process(new InboxExecutor.EventKey(CONSUMER, OrderEventsRabbitConfig.EXCHANGE, eventId), () -> recordSale.recordSale(lines));
    }

    record OrderPlaced(String orderId, List<Item> items) {
    }

    record Item(long productId, int quantity) {
    }
}
