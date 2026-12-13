package com.eshop.ordering.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.eshop.ordering.domain.model.CartSnapshot;
import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.OrderLine;
import com.eshop.ordering.domain.model.ShippingAddress;
import com.nacionservicios.emv.outbox.OutboxEvents;
import com.nacionservicios.emv.outbox.OutboxMessage;
import com.nacionservicios.emv.outbox.OutboxRecorder;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class OutboxOrderEventsTest {

    private final OutboxRecorder recorder = mock(OutboxRecorder.class);
    private final OutboxOrderEvents events = new OutboxOrderEvents(
            new OutboxEvents(recorder, JsonMapper.builder().build()::writeValueAsString));

    @Test
    void orderPlaced_whenCalled_thenRecordsACloudEventKeyedByOrderWithTheCartVersion() throws Exception {
        var lantern = new OrderLine(1L, "Camping Lantern", new BigDecimal("19.99"), "Blue", 2);
        var order = Order.place("swn", new CartSnapshot(List.of(lantern), 4),
                new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1"));

        events.orderPlaced(order, 4);

        var captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(recorder).record(captor.capture());
        var message = captor.getValue();
        assertThat(message.destination()).isEqualTo("orders.placed.v1");
        assertThat(message.key()).isEqualTo(order.id().toString());
        assertThat(message.type()).isEqualTo("com.eshop.ordering.order.placed.v1");
        var json = JsonMapper.builder().build().readTree(message.payload());
        assertThat(json.get("orderId").asString()).isEqualTo(order.id().toString());
        assertThat(json.get("userName").asString()).isEqualTo("swn");
        assertThat(json.get("cartVersion").asLong()).isEqualTo(4);
        assertThat(json.get("total").asString()).isEqualTo("39.98");
        assertThat(json.get("items").get(0).get("productId").asLong()).isEqualTo(1);
        assertThat(json.get("items").get(0).get("quantity").asInt()).isEqualTo(2);
    }

    @Test
    void orderPlaced_whenCalledTwiceForTheSameOrder_thenUsesTheSameEventIdSoConsumersCanDedupe() {
        var order = Order.place("swn", new CartSnapshot(List.of(new OrderLine(1L, "X", new BigDecimal("1.00"), "Blue", 1)), 1),
                new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1"));

        events.orderPlaced(order, 1);
        events.orderPlaced(order, 1);

        var captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(recorder, org.mockito.Mockito.times(2)).record(captor.capture());
        assertThat(captor.getAllValues().get(0).id()).isEqualTo(captor.getAllValues().get(1).id());
    }
}
