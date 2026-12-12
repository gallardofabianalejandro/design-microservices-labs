package com.eshop.basket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.yaml.snakeyaml.Yaml;

/** El contrato escrito a mano (openapi/basket.yaml) y lo que el codigo expone no pueden divergir. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class OpenApiContractTest {

    private static final Set<String> METHODS = Set.of("get", "post", "put", "delete", "patch");

    private final MockMvc mvc;

    @Autowired
    OpenApiContractTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> operations(Map<String, Object> doc) {
        var result = new TreeSet<String>();
        ((Map<String, Map<String, Object>>) doc.get("paths")).forEach((path, item) -> {
            if (path.startsWith("/api/v1")) {
                item.keySet().stream()
                        .filter(METHODS::contains)
                        .forEach(method -> result.add(method.toUpperCase() + " " + path));
            }
        });
        return result;
    }

    @Test
    @SuppressWarnings("unchecked")
    void contract_whenComparedWithTheRunningApi_thenSameOperationsUnderV1() throws Exception {
        Map<String, Object> written = new Yaml().load(Files.readString(Path.of("openapi", "basket.yaml")));
        var json = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        Map<String, Object> actual = new Yaml().load(json);

        assertThat(operations(actual))
                .containsExactly(
                        "DELETE /api/v1/cart",
                        "DELETE /api/v1/cart/items/{productId}",
                        "GET /api/v1/cart",
                        "PUT /api/v1/cart/items/{productId}")
                .isEqualTo(operations(written));
    }
}
