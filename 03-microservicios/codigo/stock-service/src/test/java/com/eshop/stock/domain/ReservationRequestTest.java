package com.eshop.stock.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReservationLine;
import com.eshop.stock.domain.model.ReservationRequest;
import com.eshop.stock.domain.model.ReservationStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReservationRequestTest {

    private static final UUID ORDER = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Test
    void new_whenLinesRepeatProduct_thenMergedAndSortedByProduct() {
        var request = new ReservationRequest(ORDER, "k1", List.of(
                new ReservationLine(3, 2), new ReservationLine(1, 1), new ReservationLine(3, 5)));

        assertThat(request.lines()).containsExactly(new ReservationLine(1, 1), new ReservationLine(3, 7));
    }

    @Test
    void new_whenNoLines_thenRejected() {
        assertThatThrownBy(() -> new ReservationRequest(ORDER, "k1", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void new_whenKeyBlank_thenRejected() {
        assertThatThrownBy(() -> new ReservationRequest(ORDER, " ", List.of(new ReservationLine(1, 1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fingerprint_whenSameContentInAnyOrder_thenEqual() {
        var a = new ReservationRequest(ORDER, "k1", List.of(new ReservationLine(1, 1), new ReservationLine(2, 2)));
        var b = new ReservationRequest(ORDER, "otra", List.of(new ReservationLine(2, 2), new ReservationLine(1, 1)));

        assertThat(a.fingerprint()).isEqualTo(b.fingerprint()).hasSize(64);
    }

    @Test
    void fingerprint_whenQuantityOrOrderDiffers_thenDifferent() {
        var base = new ReservationRequest(ORDER, "k1", List.of(new ReservationLine(1, 1)));
        var otherQuantity = new ReservationRequest(ORDER, "k1", List.of(new ReservationLine(1, 2)));
        var otherOrder = new ReservationRequest(UUID.randomUUID(), "k1", List.of(new ReservationLine(1, 1)));

        assertThat(base.fingerprint()).isNotEqualTo(otherQuantity.fingerprint()).isNotEqualTo(otherOrder.fingerprint());
    }

    @Test
    void reserved_whenBuiltFromRequest_thenDeterministicIdAndReservedStatus() {
        var request = new ReservationRequest(ORDER, "k1", List.of(new ReservationLine(1, 1)));

        var first = Reservation.reserved(request);
        var second = Reservation.reserved(request);

        assertThat(first.id()).isEqualTo(second.id());
        assertThat(first.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(first.orderId()).isEqualTo(ORDER);
        assertThat(first.idempotencyKey()).isEqualTo("k1");
        assertThat(first.requestHash()).isEqualTo(request.fingerprint());
        assertThat(first.lines()).isEqualTo(request.lines());
    }
}
