package com.eshop.monolith.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.monolith.TestcontainersConfig;
import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.basket.infrastructure.persistence.JpaCartRepositoryAdapter;
import com.eshop.monolith.catalog.infrastructure.persistence.JpaProductRepositoryAdapter;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import com.eshop.monolith.ordering.infrastructure.persistence.JpaOrderRepositoryAdapter;
import com.nacionservicios.emv.persistence.autoconfigure.PersistenceAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Slice JPA contra PostgreSQL real (Testcontainers + Flyway). Cada test hace rollback. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ImportAutoConfiguration(PersistenceAutoConfiguration.class)
@Import({
    TestcontainersConfig.class,
    JpaProductRepositoryAdapter.class,
    JpaCartRepositoryAdapter.class,
    JpaOrderRepositoryAdapter.class
})
@ActiveProfiles("test")
class JpaRepositoriesTest {

    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");

    private final JpaProductRepositoryAdapter products;
    private final JpaCartRepositoryAdapter carts;
    private final JpaOrderRepositoryAdapter orders;
    private final TestEntityManager entityManager;

    @Autowired
    JpaRepositoriesTest(
            JpaProductRepositoryAdapter products,
            JpaCartRepositoryAdapter carts,
            JpaOrderRepositoryAdapter orders,
            TestEntityManager entityManager) {
        this.products = products;
        this.carts = carts;
        this.orders = orders;
        this.entityManager = entityManager;
    }

    private static Order at(Order order, long secondsAfterEpoch) {
        return new Order(
                order.id(),
                order.userName(),
                order.items(),
                order.totalPrice(),
                order.address(),
                java.time.Instant.parse("2026-01-01T00:00:00Z").plusSeconds(secondsAfterEpoch),
                order.status());
    }

    @Test
    void findAll_whenMigrationsApplied_thenReturnsTheNineSeedProductsOrderedById() {
        var page = products.findAll(0, 20);
        var all = page.content();

        assertThat(page.totalElements()).isEqualTo(9);
        assertThat(all).hasSize(9);
        assertThat(all).extracting("id").containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L);
        assertThat(all.getFirst().name()).isEqualTo("Solar Powered Flashlight");
        assertThat(all.getFirst().price()).isEqualByComparingTo("19.99");
    }

    @Test
    void findById_whenUnknown_thenIsEmpty() {
        assertThat(products.findById(99L)).isEmpty();
        assertThat(products.findById(1L)).isPresent();
    }

    @Test
    void cart_whenSavedFoundAndDeleted_thenFollowsTheLifecycle() {
        var lantern = products.findById(8L).orElseThrow();
        var cart = ShoppingCart.empty("swn").addProduct(lantern);

        var saved = carts.save(cart);
        entityManager.clear();
        assertThat(saved.version()).isEqualTo(1);
        assertThat(carts.findByUserName("swn")).contains(saved);

        carts.deleteByUserName("swn");
        entityManager.flush();
        entityManager.clear();
        assertThat(carts.findByUserName("swn")).isEmpty();
    }

    @Test
    void cart_whenSavedAgain_thenReplacesItsItemsKeepingOrder() {
        var first = products.findById(1L).orElseThrow();
        var second = products.findById(2L).orElseThrow();
        carts.save(ShoppingCart.empty("swn").addProduct(first).addProduct(second));
        entityManager.clear();

        carts.save(
                carts.findByUserName("swn").orElseThrow().changeQuantity(2L, 5).removeProduct(1L));
        entityManager.clear();

        var stored = carts.findByUserName("swn").orElseThrow();
        assertThat(stored.items()).hasSize(1);
        assertThat(stored.items().getFirst().productId()).isEqualTo(2L);
        assertThat(stored.items().getFirst().quantity()).isEqualTo(5);
    }

    @Test
    void orders_whenSaved_thenAreListedOnlyForTheirUserInCreationOrder() {
        var lantern = products.findById(8L).orElseThrow();
        var older = at(Order.place(ShoppingCart.empty("swn").addProduct(lantern), ADDRESS), 0);
        var newer = at(Order.place(ShoppingCart.empty("swn").addProduct(lantern).addProduct(lantern), ADDRESS), 10);
        var other = Order.place(ShoppingCart.empty("otro").addProduct(lantern), ADDRESS);

        orders.save(older, "k1", "h1");
        orders.save(newer, "k2", "h2");
        orders.save(other, "k3", "h3");
        entityManager.clear();

        var page = orders.findByUserName("swn", 0, 10);
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.content()).extracting(Order::id).containsExactly(newer.id(), older.id());
        assertThat(orders.findByIdAndUserName(other.id(), "swn")).isEmpty();
        assertThat(orders.findByIdempotencyKey("swn", "k2").orElseThrow().requestHash()).isEqualTo("h2");
    }

    @Test
    void cart_whenSavedWithStaleVersion_thenThrowsConcurrentModification() {
        var lantern = products.findById(8L).orElseThrow();
        var saved = carts.save(ShoppingCart.empty("swn").addProduct(lantern));
        carts.save(saved.addProduct(lantern));
        entityManager.flush();
        entityManager.clear();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> carts.save(saved.addProduct(lantern)))
                .isInstanceOf(com.eshop.monolith.basket.domain.exception.CartConcurrentModificationException.class);
    }

    @Test
    void order_whenSaved_thenKeepsItemsAndPriceAtPurchase() {
        var lantern = products.findById(8L).orElseThrow();
        var order = Order.place(ShoppingCart.empty("swn").addProduct(lantern).addProduct(lantern), ADDRESS);

        orders.save(order, "k1", "h1");
        entityManager.clear();

        var stored = orders.findByIdAndUserName(order.id(), "swn").orElseThrow();
        assertThat(stored.items()).hasSize(1);
        assertThat(stored.items().getFirst().quantity()).isEqualTo(2);
        assertThat(stored.status()).isEqualTo(com.eshop.monolith.ordering.domain.model.OrderStatus.PLACED);
    }
}
