package com.eshop.ordering.infrastructure.messaging;

import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.OrderLine;
import com.eshop.ordering.domain.port.out.OrderEvents;
import com.nacionservicios.emv.outbox.EventSpec;
import com.nacionservicios.emv.outbox.OutboxEvents;
import java.util.List;
import org.springframework.stereotype.Component;

/** Registra OrderPlaced en el outbox dentro de la transaccion del checkout; el eventId sale del pedido, asi es estable. */
@Component
class OutboxOrderEvents implements OrderEvents {

    static final EventSpec<OrderPlaced> ORDER_PLACED =
            EventSpec.of("orders.placed.v1", "com.eshop.ordering.order.placed.v1", OrderPlaced::orderId);

    private final OutboxEvents events;

    OutboxOrderEvents(OutboxEvents events) {
        this.events = events;
    }

    @Override
    public void orderPlaced(Order order, long cartVersion) {
        events.publish(ORDER_PLACED, new OrderPlaced(order.id().toString(), order.userName(), cartVersion,
                order.totalPrice().toPlainString(), order.items().stream().map(Item::of).toList()));
    }

    record OrderPlaced(String orderId, String userName, long cartVersion, String total, List<Item> items) {
    }

    record Item(long productId, String name, int quantity, String unitPrice) {

        static Item of(OrderLine line) {
            return new Item(line.productId(), line.productName(), line.quantity(), line.price().toPlainString());
        }
    }
}
