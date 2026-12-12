package com.eshop.basket.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.basket.TestcontainersConfig;
import com.eshop.basket.domain.exception.CartConcurrentModificationException;
import com.eshop.basket.domain.model.CatalogProduct;
import com.eshop.basket.domain.model.ShoppingCart;
import com.eshop.basket.infrastructure.persistence.JpaCartRepositoryAdapter;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Slice JPA contra PostgreSQL real (Testcontainers + Flyway). Cada test hace rollback. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import({TestcontainersConfig.class, JpaCartRepositoryAdapter.class})
@ActiveProfiles("test")
class JpaCartRepositoryAdapterTest {

    private static final CatalogProduct FIRST = new CatalogProduct(1L, "Solar Powered Flashlight", new BigDecimal("19.99"));
    private static final CatalogProduct SECOND = new CatalogProduct(2L, "Hiking Poles", new BigDecimal("24.99"));

    private final JpaCartRepositoryAdapter carts;
    private final TestEntityManager entityManager;

    @Autowired
    JpaCartRepositoryAdapterTest(JpaCartRepositoryAdapter carts, TestEntityManager entityManager) {
        this.carts = carts;
        this.entityManager = entityManager;
    }

    @Test
    void cart_whenSavedFoundAndDeleted_thenFollowsTheLifecycle() {
        var saved = carts.save(ShoppingCart.empty("swn").addProduct(FIRST));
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
        carts.save(ShoppingCart.empty("swn").addProduct(FIRST).addProduct(SECOND));
        entityManager.clear();

        carts.save(carts.findByUserName("swn").orElseThrow().changeQuantity(2L, 5).removeProduct(1L));
        entityManager.clear();

        var stored = carts.findByUserName("swn").orElseThrow();
        assertThat(stored.items()).hasSize(1);
        assertThat(stored.items().getFirst().productId()).isEqualTo(2L);
        assertThat(stored.items().getFirst().quantity()).isEqualTo(5);
    }

    @Test
    void cart_whenSavedWithStaleVersion_thenThrowsConcurrentModification() {
        var saved = carts.save(ShoppingCart.empty("swn").addProduct(FIRST));
        carts.save(saved.addProduct(FIRST));
        entityManager.flush();
        entityManager.clear();

        assertThatThrownBy(() -> carts.save(saved.addProduct(FIRST)))
                .isInstanceOf(CartConcurrentModificationException.class);
    }

    @Test
    void deleteByUserName_whenThereIsNoCart_thenDoesNothing() {
        carts.deleteByUserName("nadie");

        assertThat(carts.findByUserName("nadie")).isEmpty();
    }
}
