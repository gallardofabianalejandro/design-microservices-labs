package com.eshop.bff.infrastructure;

import static com.eshop.bff.support.BffTestSupport.CATALOG;
import static com.eshop.bff.support.BffTestSupport.graphql;
import static com.eshop.bff.support.BffTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BffQueryLimitsIntegrationTest extends BffIntegrationSupport {

    @Test
    void graphql_whenQueryIsDeeperThanLimit_thenRejectedBeforeAnyUpstreamCall() {
        var deep = "{ __schema { types { fields { type { ofType { ofType { ofType { ofType { name } } } } } } } } }";

        var response = graphql(client, validToken("ana"), deep);

        assertThat(response.getBody()).containsIgnoringCase("depth");
        assertThat(response.getBody()).doesNotContain("\"types\"");
        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void graphql_whenQueryIsComplexerThanLimit_thenRejectedBeforeAnyUpstreamCall() {
        var query = new StringBuilder("{ ");
        for (int i = 0; i < 80; i++) {
            query.append("p").append(i).append(": product(id: ").append(i + 1).append(") { id name } ");
        }
        query.append('}');

        var response = graphql(client, validToken("ana"), query.toString());

        assertThat(response.getBody()).containsIgnoringCase("complexity");
        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void graphql_whenQueryIsWithinLimits_thenExecuted() {
        CATALOG.route("/api/v1/products/1", 200, com.eshop.bff.support.BffTestSupport.productJson(1));

        var response = graphql(client, validToken("ana"), "{ product(id: 1) { id } }");

        assertThat(response.getBody()).contains("\"id\":\"1\"");
    }
}
