package com.eshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.ordering.domain.model.ShippingAddress;
import com.eshop.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.ordering.domain.port.in.ListOrdersUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Reinicio real: se apaga la aplicacion, se levanta otra contra la misma base y los pedidos siguen ahi. */
class PersistenceSurvivesRestartTest {

    private static final String KEY = "6f1c2c1e-0a54-4a5e-9f3a-0d5d6f8f9a11";

    @Test
    void data_whenApplicationRestarts_thenOrdersAreStillThere() {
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
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("swn", null));

            try (var first = new SpringApplicationBuilder(Application.class, FakeCartConfig.class, FakeServicesConfig.class)
                    .web(WebApplicationType.SERVLET)
                    .run(args)) {
                first.getBean(FakeCartConfig.FakeCarts.class).put("swn", 8, 2);
                first.getBean(CheckoutUseCase.class)
                        .checkout("swn", new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1"), "tok_visa", KEY);
            }

            try (var second = new SpringApplicationBuilder(Application.class, FakeCartConfig.class, FakeServicesConfig.class)
                    .web(WebApplicationType.SERVLET)
                    .run(args)) {
                var orders = second.getBean(ListOrdersUseCase.class).listOrders("swn", 0, 10);
                assertThat(orders.totalElements()).isEqualTo(1);
                assertThat(orders.content().getFirst().items().getFirst().quantity()).isEqualTo(2);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
    }
}
