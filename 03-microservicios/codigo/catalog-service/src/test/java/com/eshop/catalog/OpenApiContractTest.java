package com.eshop.catalog;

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

/** El contrato escrito a mano (openapi/catalog.yaml) y lo que el codigo expone no pueden divergir. */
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
        var written = Path.of("openapi", "catalog.yaml");

        assertThat(OpenApiContract.assertSameOperations(written, live, "/api/v1")).containsExactly("GET /api/v1/products", "GET /api/v1/products/by-ids", "GET /api/v1/products/top-sold", "GET /api/v1/products/{id}", "PUT /api/v1/products/{id}/price");
        OpenApiContract.assertSameSchemas(written, live, Set.of("Page", "Problem"));
    }
}
