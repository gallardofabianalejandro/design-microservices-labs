package com.eshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.ordering.domain.port.out.StockClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Sin configurar el transporte el cliente de stock es REST, y es el unico. */
@SpringBootTest
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class StockTransportDefaultTest {

    private final ApplicationContext context;

    StockTransportDefaultTest(ApplicationContext context) {
        this.context = context;
    }

    @Test
    void context_whenTransportNotConfigured_thenExactlyTheRestStockClientIsActive() {
        var clients = context.getBeansOfType(StockClient.class);

        assertThat(clients).hasSize(1);
        assertThat(clients.values().iterator().next().getClass().getSimpleName()).isEqualTo("StockHttpAdapter");
    }
}
