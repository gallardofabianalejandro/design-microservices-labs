package com.eshop.stock.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.stock.domain.model.ReservationLine;
import com.eshop.stock.domain.model.StockLevel;
import org.junit.jupiter.api.Test;

class ReservationLineTest {

    @Test
    void new_whenQuantityBelowOne_thenRejected() {
        assertThatThrownBy(() -> new ReservationLine(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void new_whenProductIdNotPositive_thenRejected() {
        assertThatThrownBy(() -> new ReservationLine(0, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void stockLevel_whenAvailableNegative_thenRejected() {
        assertThatThrownBy(() -> new StockLevel(1, -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
