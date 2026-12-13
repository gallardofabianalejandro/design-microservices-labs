package com.eshop.stock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nacionservicios.emv.testing.openapi.OpenApiContract;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** El contrato escrito a mano (openapi/stock.yaml) y lo que el codigo expone no pueden divergir. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class OpenApiContractTest {

    private final MockMvc mvc;

    @Autowired
    OpenApiContractTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void contract_whenComparedWithTheRunningApi_thenSameOperationsAndSchemas() throws Exception {
        var live = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        var written = Path.of("openapi", "stock.yaml");

        assertThat(OpenApiContract.assertSameOperations(written, live, "/api/v1")).containsExactly("GET /api/v1/stock/{productId}", "POST /api/v1/reservations", "POST /api/v1/reservations/{orderId}/commit", "POST /api/v1/reservations/{orderId}/release");
        OpenApiContract.assertSameSchemas(written, live, Set.of("Problem"));
    }
}
