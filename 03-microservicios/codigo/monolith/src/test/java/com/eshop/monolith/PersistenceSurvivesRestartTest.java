package com.eshop.monolith;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.monolith.basket.domain.port.in.GetCartUseCase;
import com.eshop.monolith.basket.domain.port.in.SetCartItemQuantityUseCase;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import com.eshop.monolith.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.ordering.domain.port.in.ListOrdersUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Reinicio real: se apaga la aplicacion, se levanta otra contra la misma base y los datos siguen ahi. */
class PersistenceSurvivesRestartTest {

    private static final String KEY = "6f1c2c1e-0a54-4a5e-9f3a-0d5d6f8f9a11";

    @Test
    void data_whenApplicationRestarts_thenCartAndOrdersAreStillThere() {
        try (var postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16-alpine"))) {
            postgres.start();
            String[] args = {
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword(),
                "--spring.profiles.active=test",
                "--spring.main.banner-mode=off",
                "--server.port=0"
            };

            try (var first = new SpringApplicationBuilder(Application.class, FakeCatalogConfig.class)
                    .web(WebApplicationType.SERVLET)
                    .run(args)) {
                var cartOps = first.getBean(SetCartItemQuantityUseCase.class);
                var cart = cartOps.setQuantity("swn", 8L, 2, 0);
                first.getBean(CheckoutUseCase.class)
                        .checkout("swn", new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1"), KEY);
                cartOps.setQuantity("swn", 1L, 1, 0);
                assertThat(cart.version()).isEqualTo(1);
            }

            try (var second = new SpringApplicationBuilder(Application.class, FakeCatalogConfig.class)
                    .web(WebApplicationType.SERVLET)
                    .run(args)) {
                var cart = second.getBean(GetCartUseCase.class).getCart("swn");
                var orders = second.getBean(ListOrdersUseCase.class).listOrders("swn", 0, 10).content();
                var replay = second.getBean(CheckoutUseCase.class)
                        .checkout("swn", new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1"), KEY);
                assertThat(replay.replayed()).isTrue();
                assertThat(replay.order().id()).isEqualTo(orders.getFirst().id());

                assertThat(cart.items()).extracting("productId").containsExactly(1L);
                assertThat(orders).hasSize(1);
                assertThat(orders.getFirst().totalPrice()).isEqualByComparingTo("39.98");
            }
        }
    }
}
