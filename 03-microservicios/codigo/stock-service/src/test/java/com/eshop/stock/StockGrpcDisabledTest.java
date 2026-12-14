package com.eshop.stock;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.stock.api.grpc.StockGrpcService;
import com.eshop.stock.api.rest.StockController;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Con gRPC apagado el servicio arranca igual, solo con REST, y no queda ningun servicio gRPC expuesto. */
@SpringBootTest(properties = {"app.infra.grpc.enabled=false", "spring.grpc.server.enabled=false"})
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class StockGrpcDisabledTest {

    private final ApplicationContext context;

    StockGrpcDisabledTest(ApplicationContext context) {
        this.context = context;
    }

    @Test
    void context_whenGrpcDisabled_thenRestControllerExistsAndGrpcServiceDoesNot() {
        assertThat(context.getBeansOfType(StockController.class)).hasSize(1);
        assertThat(context.getBeansOfType(StockGrpcService.class)).isEmpty();
    }
}
