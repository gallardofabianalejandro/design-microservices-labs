package com.eshop.stock.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.stock.domain.exception.IdempotencyKeyReusedException;
import com.eshop.stock.domain.exception.OutOfStockException;
import com.eshop.stock.domain.exception.StockItemNotFoundException;
import org.junit.jupiter.api.Test;

class StockExceptionsTest {

    @Test
    void outOfStock_whenCreated_thenCarriesTheProduct() {
        var e = new OutOfStockException(7);

        assertThat(e.productId()).isEqualTo(7);
        assertThat(e).hasMessageContaining("7");
    }

    @Test
    void messages_whenCreated_thenNameTheKeyAndProduct() {
        assertThat(new IdempotencyKeyReusedException("abc")).hasMessageContaining("abc");
        assertThat(new StockItemNotFoundException(42)).hasMessageContaining("42");
    }
}
