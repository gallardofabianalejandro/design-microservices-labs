package com.eshop.bff.infrastructure;

import static com.eshop.bff.support.BffTestSupport.graphql;
import static com.eshop.bff.support.BffTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles({"test", "production"})
class BffProductionIntegrationTest extends BffIntegrationSupport {

    @Test
    void introspection_whenProfileIsProduction_thenRejected() {
        var response = graphql(client, validToken("ana"), "{ __schema { queryType { name } } }");

        assertThat(response.getBody()).doesNotContain("queryType").doesNotContain("\"Query\"");
        assertThat(response.getBody()).contains("errors");
    }

    @Test
    void typename_whenProfileIsProduction_thenStillAnswers() {
        var response = graphql(client, validToken("ana"), "{ __typename }");

        assertThat(response.getBody()).contains("Query");
    }
}
