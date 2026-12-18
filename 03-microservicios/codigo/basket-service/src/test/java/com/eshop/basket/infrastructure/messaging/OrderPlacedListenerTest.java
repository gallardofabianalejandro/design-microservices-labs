package com.eshop.basket.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.eshop.basket.domain.exception.CartVersionMismatchException;
import com.eshop.basket.domain.port.in.ClearCartUseCase;
import com.nacionservicios.emv.core.idempotency.InMemoryIdempotencyStore;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

class OrderPlacedListenerTest {

    private static final String PAYLOAD = "{\"orderId\":\"o-1\",\"userName\":\"swn\",\"cartVersion\":4,\"total\":\"39.98\",\"items\":[]}";

    private final ClearCartUseCase clearCart = mock(ClearCartUseCase.class);
    private final OrderPlacedListener listener = new OrderPlacedListener(new InMemoryIdempotencyStore(), new OrderPlacedEffect(clearCart),
            JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build());

    private static ConsumerRecord<String, String> record(String eventId, String payload) {
        var record = new ConsumerRecord<>("orders.placed.v1", 0, 7L, "o-1", payload);
        record.headers().add("ce_id", eventId.getBytes(StandardCharsets.UTF_8));
        return record;
    }

    @Test
    void listen_whenOrderPlaced_thenClearsTheCartAtTheOrderedVersion() {
        listener.listen(record("evt-1", PAYLOAD));

        verify(clearCart).clearCart("swn", 4);
    }

    @Test
    void listen_whenTheCartChangedAfterTheOrder_thenKeepsTheNewCartAndDoesNotFail() {
        doThrow(new CartVersionMismatchException(4, 6)).when(clearCart).clearCart("swn", 4);

        listener.listen(record("evt-1", PAYLOAD));

        verify(clearCart).clearCart("swn", 4);
    }

    @Test
    void listen_whenTheSameEventArrivesTwice_thenClearsOnlyOnce() {
        listener.listen(record("evt-1", PAYLOAD));
        listener.listen(record("evt-1", PAYLOAD));

        verify(clearCart, org.mockito.Mockito.times(1)).clearCart("swn", 4);
    }

    @Test
    void listen_whenThePayloadIsNotAnOrder_thenFailsSoItGoesToTheDeadLetter() {
        assertThatThrownBy(() -> listener.listen(record("evt-2", "no es json")))
                .isInstanceOf(RuntimeException.class);
        verify(clearCart, never()).clearCart(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void listen_whenAProcessingFailureIsRetried_thenTheSecondAttemptRuns() {
        doThrow(new IllegalStateException("db caida")).doNothing().when(clearCart).clearCart("swn", 4);

        assertThatThrownBy(() -> listener.listen(record("evt-3", PAYLOAD))).isInstanceOf(IllegalStateException.class);
        listener.listen(record("evt-3", PAYLOAD));

        verify(clearCart, org.mockito.Mockito.times(2)).clearCart("swn", 4);
        assertThat(true).isTrue();
    }
}
