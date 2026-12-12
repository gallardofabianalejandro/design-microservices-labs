package com.eshop.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.catalog.domain.model.Product;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductTest {

    @Test
    void constructor_whenPriceHasManyDecimals_thenRoundsToTwo() {
        var product = new Product(1L, "Hiking Poles", "Ideal para camping", new BigDecimal("24.999"), "p2.png");

        assertThat(product.price()).isEqualByComparingTo("25.00");
    }

    @Test
    void constructor_whenTextHasSurroundingSpaces_thenStripsThem() {
        var product = new Product(1L, "  Lantern  ", " desc ", BigDecimal.ONE, " p.png ");

        assertThat(product.name()).isEqualTo("Lantern");
        assertThat(product.description()).isEqualTo("desc");
        assertThat(product.imageUrl()).isEqualTo("p.png");
    }

    @Test
    void constructor_whenNameIsBlank_thenThrows() {
        assertThatThrownBy(() -> new Product(1L, " ", "desc", BigDecimal.ONE, "p.png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void constructor_whenNameIsTooLong_thenThrows() {
        assertThatThrownBy(() -> new Product(1L, "x".repeat(101), "desc", BigDecimal.ONE, "p.png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100");
    }

    @Test
    void constructor_whenPriceIsNegative_thenThrows() {
        assertThatThrownBy(() -> new Product(1L, "Algo", "desc", new BigDecimal("-1"), "p.png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
    }

    @Test
    void constructor_whenPriceIsNull_thenThrows() {
        assertThatThrownBy(() -> new Product(1L, "Algo", "desc", null, "p.png"))
                .isInstanceOf(NullPointerException.class);
    }
}
