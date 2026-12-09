package com.eshop.monolith.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.basket.domain.exception.CartItemNotFoundException;
import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.catalog.domain.model.Product;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ShoppingCartTest {

    private static final Product LANTERN = new Product(1L, "Solar Powered Flashlight", "desc", new BigDecimal("19.99"), "p1.png");
    private static final Product POLES = new Product(2L, "Hiking Poles", "desc", new BigDecimal("24.99"), "p2.png");

    @Test
    void empty_whenCreated_thenHasNoItemsAndZeroTotal() {
        var cart = ShoppingCart.empty("swn");

        assertThat(cart.isEmpty()).isTrue();
        assertThat(cart.total()).isEqualByComparingTo("0");
        assertThat(cart.userName()).isEqualTo("swn");
    }

    @Test
    void addProduct_whenNew_thenAddsItemWithQuantityOneAndDefaultColor() {
        var cart = ShoppingCart.empty("swn").addProduct(LANTERN);

        assertThat(cart.items()).hasSize(1);
        var item = cart.items().getFirst();
        assertThat(item.productId()).isEqualTo(1L);
        assertThat(item.productName()).isEqualTo("Solar Powered Flashlight");
        assertThat(item.price()).isEqualByComparingTo("19.99");
        assertThat(item.quantity()).isEqualTo(1);
        assertThat(item.color()).isEqualTo("Blue");
    }

    @Test
    void addProduct_whenAlreadyInCart_thenIncreasesQuantityInsteadOfDuplicating() {
        var cart = ShoppingCart.empty("swn").addProduct(LANTERN).addProduct(LANTERN);

        assertThat(cart.items()).hasSize(1);
        assertThat(cart.items().getFirst().quantity()).isEqualTo(2);
    }

    @Test
    void addProduct_whenCalled_thenOriginalCartIsNotModified() {
        var original = ShoppingCart.empty("swn");

        original.addProduct(LANTERN);

        assertThat(original.isEmpty()).isTrue();
    }

    @Test
    void total_whenSeveralItems_thenSumsPriceTimesQuantity() {
        var cart = ShoppingCart.empty("swn").addProduct(LANTERN).addProduct(LANTERN).addProduct(POLES);

        assertThat(cart.total()).isEqualByComparingTo("64.97");
    }

    @Test
    void removeProduct_whenPresent_thenRemovesIt() {
        var cart = ShoppingCart.empty("swn").addProduct(LANTERN).addProduct(POLES).removeProduct(1L);

        assertThat(cart.items()).extracting("productId").containsExactly(2L);
    }

    @Test
    void removeProduct_whenMissing_thenThrowsDomainException() {
        var cart = ShoppingCart.empty("swn").addProduct(LANTERN);

        assertThatThrownBy(() -> cart.removeProduct(99L)).isInstanceOf(CartItemNotFoundException.class);
    }

    @Test
    void changeQuantity_whenValid_thenUpdatesTheItem() {
        var cart = ShoppingCart.empty("swn").addProduct(LANTERN).changeQuantity(1L, 5);

        assertThat(cart.items().getFirst().quantity()).isEqualTo(5);
        assertThat(cart.total()).isEqualByComparingTo("99.95");
    }

    @Test
    void changeQuantity_whenZeroOrNegative_thenThrows() {
        var cart = ShoppingCart.empty("swn").addProduct(LANTERN);

        assertThatThrownBy(() -> cart.changeQuantity(1L, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void changeQuantity_whenItemMissing_thenThrowsDomainException() {
        assertThatThrownBy(() -> ShoppingCart.empty("swn").changeQuantity(1L, 2))
                .isInstanceOf(CartItemNotFoundException.class);
    }

    @Test
    void setQuantity_whenProductNotInCart_thenAddsLineWithThatQuantity() {
        var cart = ShoppingCart.empty("swn").setQuantity(LANTERN, 4);

        assertThat(cart.items().getFirst().quantity()).isEqualTo(4);
    }

    @Test
    void setQuantity_whenRepeated_thenIsIdempotent() {
        var once = ShoppingCart.empty("swn").setQuantity(LANTERN, 2);

        assertThat(once.setQuantity(LANTERN, 2)).isEqualTo(once);
    }

    @Test
    void constructor_whenVersionIsNegative_thenThrows() {
        assertThatThrownBy(() -> new ShoppingCart("swn", java.util.List.of(), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_whenUserNameIsBlank_thenThrows() {
        assertThatThrownBy(() -> ShoppingCart.empty(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
