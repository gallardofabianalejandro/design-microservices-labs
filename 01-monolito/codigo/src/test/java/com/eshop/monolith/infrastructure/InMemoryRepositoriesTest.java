package com.eshop.monolith.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.model.ShippingAddress;
import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.infrastructure.persistence.InMemoryCartRepository;
import com.eshop.monolith.infrastructure.persistence.InMemoryOrderRepository;
import com.eshop.monolith.infrastructure.persistence.InMemoryProductRepository;
import org.junit.jupiter.api.Test;

class InMemoryRepositoriesTest {

    @Test
    void findAll_whenStarted_thenReturnsTheNineSeedProductsOrderedById() {
        var all = new InMemoryProductRepository().findAll();

        assertThat(all).hasSize(9);
        assertThat(all).extracting("id").containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L);
        assertThat(all.getFirst().name()).isEqualTo("Solar Powered Flashlight");
    }

    @Test
    void findById_whenUnknown_thenIsEmpty() {
        assertThat(new InMemoryProductRepository().findById(99L)).isEmpty();
        assertThat(new InMemoryProductRepository().findById(1L)).isPresent();
    }

    @Test
    void cart_whenSavedFoundAndDeleted_thenFollowsTheLifecycle() {
        var repository = new InMemoryCartRepository();
        var cart = ShoppingCart.empty("swn");

        repository.save(cart);
        assertThat(repository.findByUserName("swn")).contains(cart);

        repository.deleteByUserName("swn");
        assertThat(repository.findByUserName("swn")).isEmpty();
    }

    @Test
    void orders_whenSaved_thenAreListedOnlyForTheirUser() {
        var repository = new InMemoryOrderRepository();
        var products = new InMemoryProductRepository();
        var address = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");
        var mine = Order.place(ShoppingCart.empty("swn").addProduct(products.findById(1L).orElseThrow()), address);
        var other = Order.place(ShoppingCart.empty("otro").addProduct(products.findById(2L).orElseThrow()), address);

        repository.save(mine);
        repository.save(other);

        assertThat(repository.findByUserName("swn")).containsExactly(mine);
    }
}
