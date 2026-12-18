package com.eshop.catalog.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.catalog.TestcontainersConfig;
import com.eshop.catalog.infrastructure.persistence.JpaProductRepositoryAdapter;
import com.nacionservicios.emv.persistence.autoconfigure.PersistenceAutoConfiguration;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Slice JPA contra PostgreSQL real (Testcontainers + Flyway). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ImportAutoConfiguration(PersistenceAutoConfiguration.class)
@Import({TestcontainersConfig.class, JpaProductRepositoryAdapter.class})
@ActiveProfiles("test")
class JpaProductRepositoryAdapterTest {

    private final JpaProductRepositoryAdapter products;
    private final JdbcTemplate jdbc;
    private final jakarta.persistence.EntityManager entityManager;

    @Autowired
    JpaProductRepositoryAdapterTest(JpaProductRepositoryAdapter products, JdbcTemplate jdbc,
            jakarta.persistence.EntityManager entityManager) {
        this.products = products;
        this.jdbc = jdbc;
        this.entityManager = entityManager;
    }

    @Test
    void findAll_whenSeeded_thenReturnsNineProductsOrderedById() {
        var page = products.findAll(0, 20);

        assertThat(page.totalElements()).isEqualTo(9);
        assertThat(page.content()).extracting("id").containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L);
    }

    @Test
    void updatePrice_whenProductExists_thenPersistsAndReturnsIt() {
        var updated = products.updatePrice(8L, new BigDecimal("21.50")).orElseThrow();
        entityManager.flush();

        assertThat(updated.price()).isEqualByComparingTo("21.50");
        assertThat(jdbc.queryForObject("select price from catalog.product where id = 8", BigDecimal.class))
                .isEqualByComparingTo("21.50");
    }

    @Test
    void updatePrice_whenProductMissing_thenEmpty() {
        assertThat(products.updatePrice(999L, new BigDecimal("1.00"))).isEmpty();
    }

    @Test
    void findAll_whenSecondPageOfFour_thenReturnsProductsFiveToEight() {
        var page = products.findAll(1, 4);

        assertThat(page.content()).extracting("id").containsExactly(5L, 6L, 7L, 8L);
        assertThat(page.totalElements()).isEqualTo(9);
    }

    @Test
    void findById_whenProductExists_thenMapsAllFields() {
        var lantern = products.findById(8L).orElseThrow();

        assertThat(lantern.name()).isEqualTo("Camping Lantern");
        assertThat(lantern.price()).isEqualByComparingTo(new BigDecimal("19.99"));
        assertThat(lantern.imageUrl()).isEqualTo("product8.png");
    }

    @Test
    void findByIds_whenManyIds_thenOneSelectAndMissingOnesAreOmitted(@Autowired jakarta.persistence.EntityManagerFactory emf) {
        var stats = emf.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        var found = products.findByIds(java.util.List.of(8L, 1L, 5L, 999L));

        assertThat(found).extracting("id").containsExactlyInAnyOrder(1L, 5L, 8L);
        assertThat(stats.getPrepareStatementCount()).as("consultas SQL").isEqualTo(1);
    }

    @Test
    void findById_whenProductDoesNotExist_thenEmpty() {
        assertThat(products.findById(999L)).isEmpty();
    }

    @Test
    void schema_whenListingTables_thenOnlyCatalogOwnsBusinessTables() {
        var tables = jdbc.queryForList(
                "SELECT table_schema || '.' || table_name FROM information_schema.tables"
                        + " WHERE table_schema NOT IN ('pg_catalog','information_schema') AND table_type = 'BASE TABLE'",
                String.class);

        assertThat(tables).contains("catalog.product").noneMatch(name -> name.contains("cart") || name.contains("order"));
    }
}
