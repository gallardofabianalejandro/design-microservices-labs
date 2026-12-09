package com.eshop.monolith.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.basket.domain.model.CartItem;
import com.eshop.monolith.catalog.domain.model.Product;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CartItemTest {

    @Test
    void total_whenQuantityIsThree_thenMultipliesPrice() {
        var item = new CartItem(1L, "Camping Tent", new BigDecimal("99.99"), "Blue", 3);

        assertThat(item.total()).isEqualByComparingTo("299.97");
    }

    @Test
    void constructor_whenQuantityIsZero_thenThrows() {
        assertThatThrownBy(() -> new CartItem(1L, "Camping Tent", BigDecimal.ONE, "Blue", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("quantity");
    }

    @Test
    void constructor_whenPriceIsNegative_thenThrows() {
        assertThatThrownBy(() -> new CartItem(1L, "Camping Tent", new BigDecimal("-0.01"), "Blue", 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
    }

    @Test
    void constructor_whenColorIsBlank_thenThrows() {
        assertThatThrownBy(() -> new CartItem(1L, "Camping Tent", BigDecimal.ONE, " ", 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("color");
    }

    @Test
    void constructor_whenNameIsTooLong_thenThrows() {
        assertThatThrownBy(() -> new CartItem(1L, "x".repeat(101), BigDecimal.ONE, "Blue", 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100");
    }

    @Test
    void product_whenDescriptionIsTooLong_thenThrows() {
        assertThatThrownBy(() -> new Product(1L, "Algo", "d".repeat(501), BigDecimal.ONE, "p.png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("description");
    }
}
