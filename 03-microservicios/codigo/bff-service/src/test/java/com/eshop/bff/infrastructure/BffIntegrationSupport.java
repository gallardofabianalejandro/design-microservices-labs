package com.eshop.bff.infrastructure;

import static com.eshop.bff.support.BffTestSupport.BASKET;
import static com.eshop.bff.support.BffTestSupport.CATALOG;
import static com.eshop.bff.support.BffTestSupport.ORDERING;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

/** Arranca el BFF contra tres upstreams falsos; timeouts y concurrencia chicos para que las pruebas sean rapidas. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.bff.read-timeout=700ms", "app.bff.catalog-max-concurrency=2"})
@ActiveProfiles("test")
abstract class BffIntegrationSupport {

    protected RestClient client;

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add("app.bff.catalog-url", CATALOG::url);
        registry.add("app.bff.basket-url", BASKET::url);
        registry.add("app.bff.ordering-url", ORDERING::url);
    }

    @BeforeEach
    void resetUpstreams() {
        CATALOG.clear();
        BASKET.clear();
        ORDERING.clear();
        client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }
}
