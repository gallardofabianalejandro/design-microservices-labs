package com.eshop.monolith.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.monolith.TestcontainersConfig;
import com.eshop.monolith.basket.domain.model.CatalogProduct;
import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.basket.infrastructure.persistence.JpaCartRepositoryAdapter;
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
    JpaCartRepositoryAdapter.class,
    JpaOrderRepositoryAdapter.class
})
@ActiveProfiles("test")
class JpaRepositoriesTest {

    private static final CatalogProduct LANTERN = new CatalogProduct(8L, "Camping Lantern", new java.math.BigDecimal("19.99"));
    private static final CatalogProduct FIRST = new CatalogProduct(1L, "Solar Powered Flashlight", new java.math.BigDecimal("19.99"));
    private static final CatalogProduct SECOND = new CatalogProduct(2L, "Hiking Poles", new java.math.BigDecimal("24.99"));
    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");

    private final JpaCartRepositoryAdapter carts;
    private final JpaOrderRepositoryAdapter orders;
    private final TestEntityManager entityManager;

    @Autowired
    JpaRepositoriesTest(
            JpaCartRepositoryAdapter carts,
            JpaOrderRepositoryAdapter orders,
            TestEntityManager entityManager) {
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
    void cart_whenSavedFoundAndDeleted_thenFollowsTheLifecycle() {
        var lantern = LANTERN;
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
        var first = FIRST;
        var second = SECOND;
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
        var lantern = LANTERN;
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
        var lantern = LANTERN;
        var saved = carts.save(ShoppingCart.empty("swn").addProduct(lantern));
        carts.save(saved.addProduct(lantern));
        entityManager.flush();
        entityManager.clear();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> carts.save(saved.addProduct(lantern)))
                .isInstanceOf(com.eshop.monolith.basket.domain.exception.CartConcurrentModificationException.class);
    }

    @Test
    void order_whenSaved_thenKeepsItemsAndPriceAtPurchase() {
        var lantern = LANTERN;
        var order = Order.place(ShoppingCart.empty("swn").addProduct(lantern).addProduct(lantern), ADDRESS);

        orders.save(order, "k1", "h1");
        entityManager.clear();

        var stored = orders.findByIdAndUserName(order.id(), "swn").orElseThrow();
        assertThat(stored.items()).hasSize(1);
        assertThat(stored.items().getFirst().quantity()).isEqualTo(2);
        assertThat(stored.status()).isEqualTo(com.eshop.monolith.ordering.domain.model.OrderStatus.PLACED);
    }
}
