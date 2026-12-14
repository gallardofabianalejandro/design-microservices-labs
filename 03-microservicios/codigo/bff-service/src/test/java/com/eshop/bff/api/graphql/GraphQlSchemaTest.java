package com.eshop.bff.api.graphql;

import com.eshop.bff.domain.port.in.CartQueries;
import com.eshop.bff.domain.port.in.CatalogQueries;
import com.eshop.bff.domain.port.in.OrderQueries;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** El contrato (.graphqls) y el controlador cargan juntos: protege contra un esquema roto o un campo sin mapear. */
@GraphQlTest(BffGraphQlController.class)
class GraphQlSchemaTest {

    @Autowired
    private GraphQlTester tester;

    @MockitoBean
    private CatalogQueries catalog;

    @MockitoBean
    private CartQueries cart;

    @MockitoBean
    private OrderQueries orders;

    @Test
    void schema_whenLoaded_thenQueryTypeIsExposed() {
        tester.document("{ __schema { queryType { name } } }")
                .execute()
                .path("__schema.queryType.name")
                .entity(String.class)
                .isEqualTo("Query");
    }
}
