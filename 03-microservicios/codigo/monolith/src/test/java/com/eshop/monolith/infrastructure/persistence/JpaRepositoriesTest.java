package com.eshop.monolith.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.monolith.TestcontainersConfig;
import com.eshop.monolith.ordering.domain.model.CartSnapshot;
import com.eshop.monolith.ordering.domain.model.OrderLine;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import com.eshop.monolith.ordering.infrastructure.persistence.JpaOrderRepositoryAdapter;
import com.nacionservicios.emv.persistence.autoconfigure.PersistenceAutoConfiguration;
import java.util.List;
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
    JpaOrderRepositoryAdapter.class
})
@ActiveProfiles("test")
class JpaRepositoriesTest {

    private static final OrderLine LANTERN = new OrderLine(8L, "Camping Lantern", new java.math.BigDecimal("19.99"), "Blue", 1);
    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");

    private final JpaOrderRepositoryAdapter orders;
    private final TestEntityManager entityManager;

    @Autowired
    JpaRepositoriesTest(
            JpaOrderRepositoryAdapter orders,
            TestEntityManager entityManager) {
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
    void orders_whenSaved_thenAreListedOnlyForTheirUserInCreationOrder() {
        var older = at(Order.place("swn", new CartSnapshot(List.of(LANTERN), 1), ADDRESS), 0);
        var newer = at(Order.place("swn", new CartSnapshot(List.of(LANTERN, LANTERN), 1), ADDRESS), 10);
        var other = Order.place("otro", new CartSnapshot(List.of(LANTERN), 1), ADDRESS);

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
    void order_whenSaved_thenKeepsItemsAndPriceAtPurchase() {
        var order = Order.place("swn", new CartSnapshot(List.of(new OrderLine(8L, "Camping Lantern", new java.math.BigDecimal("19.99"), "Blue", 2)), 1), ADDRESS);

        orders.save(order, "k1", "h1");
        entityManager.clear();

        var stored = orders.findByIdAndUserName(order.id(), "swn").orElseThrow();
        assertThat(stored.items()).hasSize(1);
        assertThat(stored.items().getFirst().quantity()).isEqualTo(2);
        assertThat(stored.status()).isEqualTo(com.eshop.monolith.ordering.domain.model.OrderStatus.PLACED);
    }
}
