package com.eshop.catalog.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.catalog.TestcontainersConfig;
import com.eshop.catalog.domain.model.SoldLine;
import com.eshop.catalog.infrastructure.persistence.JdbcProductSalesRepository;
import com.nacionservicios.emv.persistence.autoconfigure.PersistenceAutoConfiguration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Read model de ventas contra PostgreSQL real: el upsert acumula y el ranking sale ordenado y con el producto completo. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ImportAutoConfiguration(PersistenceAutoConfiguration.class)
@Import({TestcontainersConfig.class, JdbcProductSalesRepository.class})
@ActiveProfiles("test")
class JdbcProductSalesRepositoryTest {

    private final JdbcProductSalesRepository sales;
    private final JdbcTemplate jdbc;

    @Autowired
    JdbcProductSalesRepositoryTest(JdbcProductSalesRepository sales, JdbcTemplate jdbc) {
        this.sales = sales;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM catalog.product_sales");
    }

    @Test
    void addUnits_whenTheProductAlreadyHasSales_thenAccumulates() {
        sales.addUnits(List.of(new SoldLine(1L, 2)));
        sales.addUnits(List.of(new SoldLine(1L, 3), new SoldLine(2L, 1)));

        assertThat(jdbc.queryForObject("SELECT units FROM catalog.product_sales WHERE product_id = 1", Long.class)).isEqualTo(5L);
        assertThat(jdbc.queryForObject("SELECT units FROM catalog.product_sales WHERE product_id = 2", Long.class)).isEqualTo(1L);
    }

    @Test
    void top_whenSeveralProductsSold_thenOrdersByUnitsDescendingAndHonoursTheLimit() {
        sales.addUnits(List.of(new SoldLine(3L, 4), new SoldLine(5L, 9), new SoldLine(7L, 1)));

        var top = sales.top(2);

        assertThat(top).extracting(s -> s.product().id()).containsExactly(5L, 3L);
        assertThat(top).extracting(s -> s.units()).containsExactly(9L, 4L);
        assertThat(top.getFirst().product().name()).isNotBlank();
    }

    @Test
    void top_whenASoldProductNoLongerExistsInTheCatalog_thenItIsSkipped() {
        sales.addUnits(List.of(new SoldLine(999L, 50), new SoldLine(1L, 1)));

        assertThat(sales.top(5)).extracting(s -> s.product().id()).containsExactly(1L);
    }

    @Test
    void top_whenNothingWasSold_thenIsEmpty() {
        assertThat(sales.top(5)).isEmpty();
    }
}
