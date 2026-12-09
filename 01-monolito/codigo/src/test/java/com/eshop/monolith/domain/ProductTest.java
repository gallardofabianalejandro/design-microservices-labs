package com.eshop.monolith.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.catalog.domain.model.Product;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductTest {

    @Test
    void constructor_whenPriceHasManyDecimals_thenRoundsToTwo() {
        var product = new Product(1L, "Hiking Poles", "Ideal para camping", new BigDecimal("24.999"), "p2.png");

        assertThat(product.price()).isEqualByComparingTo("25.00");
    }

    @Test
    void constructor_whenNameIsBlank_thenThrows() {
        assertThatThrownBy(() -> new Product(1L, " ", "desc", BigDecimal.ONE, "p.png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void constructor_whenPriceIsNegative_thenThrows() {
        assertThatThrownBy(() -> new Product(1L, "Algo", "desc", new BigDecimal("-1"), "p.png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
    }
}
