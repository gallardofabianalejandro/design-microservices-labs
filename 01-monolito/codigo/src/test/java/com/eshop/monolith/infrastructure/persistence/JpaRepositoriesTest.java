package com.eshop.monolith.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.monolith.TestcontainersConfig;
import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.model.ShippingAddress;
import com.eshop.monolith.domain.model.ShoppingCart;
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

    @Test
    void findAll_whenMigrationsApplied_thenReturnsTheNineSeedProductsOrderedById() {
        var all = products.findAll();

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

        carts.save(cart);
        entityManager.clear();
        assertThat(carts.findByUserName("swn")).contains(cart);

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
        var older = Order.place(ShoppingCart.empty("swn").addProduct(lantern), ADDRESS);
        var newer = Order.place(ShoppingCart.empty("swn").addProduct(lantern).addProduct(lantern), ADDRESS);
        var other = Order.place(ShoppingCart.empty("otro").addProduct(lantern), ADDRESS);

        orders.save(older);
        orders.save(newer);
        orders.save(other);
        entityManager.clear();

        assertThat(orders.findByUserName("swn")).containsExactly(older, newer);
    }
}
