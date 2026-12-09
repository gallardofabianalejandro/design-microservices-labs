package com.eshop.monolith.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.catalog.domain.model.Product;
import com.eshop.monolith.ordering.domain.exception.EmptyCartException;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ShippingAndOrderTest {

    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");

    @Test
    void shippingAddress_whenTextHasSpaces_thenStripsThem() {
        var address = new ShippingAddress(" Ana ", "Perez", " ana@example.com ", "Calle 1");

        assertThat(address.firstName()).isEqualTo("Ana");
        assertThat(address.emailAddress()).isEqualTo("ana@example.com");
    }

    @Test
    void shippingAddress_whenFirstNameIsBlank_thenThrows() {
        assertThatThrownBy(() -> new ShippingAddress(" ", "Perez", "ana@example.com", "Calle 1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("firstName");
    }

    @Test
    void shippingAddress_whenEmailIsInvalid_thenThrows() {
        assertThatThrownBy(() -> new ShippingAddress("Ana", "Perez", "no-es-un-mail", "Calle 1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("emailAddress");
    }

    @Test
    void place_whenCartHasItems_thenCopiesUserAndTotal() {
        var cart = ShoppingCart.empty("swn")
                .addProduct(new Product(1L, "Camping Tent", "desc", new BigDecimal("99.99"), "p9.png"))
                .addProduct(new Product(2L, "Camping Lantern", "desc", new BigDecimal("19.99"), "p8.png"));

        var order = Order.place(cart, ADDRESS);

        assertThat(order.id()).isNotNull();
        assertThat(order.userName()).isEqualTo("swn");
        assertThat(order.totalPrice()).isEqualByComparingTo("119.98");
        assertThat(order.address()).isEqualTo(ADDRESS);
    }

    @Test
    void place_whenCartIsEmpty_thenThrowsDomainException() {
        assertThatThrownBy(() -> Order.place(ShoppingCart.empty("swn"), ADDRESS))
                .isInstanceOf(EmptyCartException.class);
    }
}
