package com.eshop.gateway.infrastructure;

import static com.eshop.gateway.support.GatewayTestSupport.call;
import static com.eshop.gateway.support.GatewayTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.gateway.support.FakeUpstream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

/** Rollback del catalogo: CATALOG_URL apuntando al monolito devuelve /api/v1/products al monolito sin tocar codigo. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayCatalogRollbackIntegrationTest {

    private static final FakeUpstream MONOLITH = new FakeUpstream("monolith");
    private static final FakeUpstream NEW_CATALOG = new FakeUpstream("catalog");

    private final RestClient client;

    @Autowired
    GatewayCatalogRollbackIntegrationTest(@LocalServerPort int port) {
        this.client = RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.catalog-url", MONOLITH::url);
    }

    @AfterAll
    static void stop() {
        MONOLITH.close();
        NEW_CATALOG.close();
    }

    @Test
    void products_whenCatalogUrlPointsToMonolith_thenMonolithServesIt() {
        var response = call(client, HttpMethod.GET, "/api/v1/products", validToken("ana"));

        assertThat(response.getBody()).contains("monolith");
        assertThat(MONOLITH.received()).hasSize(1);
        assertThat(NEW_CATALOG.received()).isEmpty();
    }
}
