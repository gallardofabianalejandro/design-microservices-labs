package com.eshop.bff.infrastructure;

import static com.eshop.bff.support.BffTestSupport.BASKET;
import static com.eshop.bff.support.BffTestSupport.CATALOG;
import static com.eshop.bff.support.BffTestSupport.ORDERING;
import static com.eshop.bff.support.BffTestSupport.cartJson;
import static com.eshop.bff.support.BffTestSupport.graphql;
import static com.eshop.bff.support.BffTestSupport.productJson;
import static com.eshop.bff.support.BffTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class BffQueriesIntegrationTest extends BffIntegrationSupport {

    private static final String ORDER_ID = "0b0e6c1e-5f6e-4a43-9a3e-1c1f3f0b9a11";

    private static final String ORDER_JSON = "{\"id\":\"" + ORDER_ID + "\",\"items\":[{\"productId\":7,\"name\":\"Product 7\","
            + "\"unitPrice\":\"10.50\",\"quantity\":2,\"subtotal\":\"21.00\"}],\"total\":\"21.00\",\"currency\":\"USD\","
            + "\"status\":\"REJECTED\",\"createdAt\":\"2026-12-01T10:00:00Z\","
            + "\"shippingAddress\":{\"firstName\":\"Ana\",\"lastName\":\"Paz\",\"emailAddress\":\"a@b.c\",\"addressLine\":\"Calle 1\"},"
            + "\"rejectionReason\":\"OUT_OF_STOCK\"}";

    private static final String ORDERS_PAGE_JSON = "{\"content\":[{\"id\":\"" + ORDER_ID
            + "\",\"total\":\"21.00\",\"currency\":\"USD\",\"status\":\"CONFIRMED\",\"createdAt\":\"2026-12-01T10:00:00Z\"}],"
            + "\"page\":0,\"size\":50,\"totalElements\":1,\"totalPages\":1}";

    @Test
    void graphql_whenNoToken_thenUnauthorizedAndNothingReachesUpstreams() {
        var response = graphql(client, null, "{ products { page } }");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void graphql_whenInvalidToken_thenUnauthorized() {
        var response = graphql(client, "not-a-jwt", "{ products { page } }");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void products_whenCatalogResponds_thenPageIsReturnedAndPagingForwarded() {
        CATALOG.route("/api/v1/products", 200, "{\"content\":[" + productJson(1) + "," + productJson(2)
                + "],\"page\":1,\"size\":2,\"totalElements\":5,\"totalPages\":3}");

        var response = graphql(client, validToken("ana"),
                "{ products(page: 1, size: 2) { page size totalElements totalPages content { id name price currency imageUrl } } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<String>read("$.data.products.content[0].id")).isEqualTo("1");
        assertThat(json.<String>read("$.data.products.content[1].name")).isEqualTo("Product 2");
        assertThat(json.<String>read("$.data.products.content[0].price")).isEqualTo("10.50");
        assertThat(json.<Integer>read("$.data.products.totalElements")).isEqualTo(5);
        assertThat(json.<Integer>read("$.data.products.totalPages")).isEqualTo(3);
        assertThat(CATALOG.received().getFirst().uri()).isEqualTo("/api/v1/products?page=1&size=2");
    }

    @Test
    void products_whenNoArguments_thenDefaultsAreFirstPageOfTwenty() {
        CATALOG.route("/api/v1/products", 200, "{\"content\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}");

        var response = graphql(client, validToken("ana"), "{ products { size content { id } } }");

        assertThat(JsonPath.parse(response.getBody()).<Integer>read("$.data.products.size")).isEqualTo(20);
        assertThat(CATALOG.received().getFirst().uri()).isEqualTo("/api/v1/products?page=0&size=20");
    }

    @Test
    void products_whenSizeOutOfRange_thenBadRequestErrorAndCatalogNotCalled() {
        var response = graphql(client, validToken("ana"), "{ products(size: 500) { page } }");

        assertThat(JsonPath.parse(response.getBody()).<String>read("$.errors[0].extensions.code")).isEqualTo("BAD_REQUEST");
        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void product_whenExists_thenReturned() {
        CATALOG.route("/api/v1/products/7", 200, productJson(7));

        var response = graphql(client, validToken("ana"), "{ product(id: 7) { id name description price } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<String>read("$.data.product.id")).isEqualTo("7");
        assertThat(json.<String>read("$.data.product.description")).isEqualTo("Desc 7");
    }

    @Test
    void product_whenCatalogSays404_thenNullWithoutError() {
        var response = graphql(client, validToken("ana"), "{ product(id: 99) { id } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<Object>read("$.data.product")).isNull();
        assertThat(response.getBody()).doesNotContain("errors");
    }

    @Test
    void product_whenIdIsNotNumeric_thenBadRequestError() {
        var response = graphql(client, validToken("ana"), "{ product(id: \"abc\") { id } }");

        assertThat(JsonPath.parse(response.getBody()).<String>read("$.errors[0].extensions.code")).isEqualTo("BAD_REQUEST");
        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void cart_whenBasketResponds_thenItemsAreReturnedWithProductResolved() {
        BASKET.route("/api/v1/cart", 200, cartJson(1, 2));
        CATALOG.route("/api/v1/products/by-ids", 200, "[" + productJson(1) + "," + productJson(2) + "]");

        var response = graphql(client, validToken("ana"),
                "{ cart { total currency version items { productId quantity unitPrice subtotal product { id name imageUrl } } } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<String>read("$.data.cart.total")).isEqualTo("42.00");
        assertThat(json.<Integer>read("$.data.cart.version")).isEqualTo(3);
        assertThat(json.<String>read("$.data.cart.items[0].product.name")).isEqualTo("Product 1");
        assertThat(json.<String>read("$.data.cart.items[1].product.name")).isEqualTo("Product 2");
        assertThat(json.<Integer>read("$.data.cart.items[0].quantity")).isEqualTo(2);
        assertThat(response.getBody()).doesNotContain("errors");
    }

    @Test
    void cart_whenProductNotRequested_thenCatalogIsNotCalled() {
        BASKET.route("/api/v1/cart", 200, cartJson(1, 2));

        graphql(client, validToken("ana"), "{ cart { items { productId name } } }");

        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void cart_whenFiveItems_thenCatalogReceivesASingleByIdsCall() {
        BASKET.route("/api/v1/cart", 200, cartJson(1, 2, 3, 4, 5));
        CATALOG.route("/api/v1/products/by-ids", 200, "[" + productJson(1) + "," + productJson(2) + "," + productJson(3) + "," + productJson(4) + "," + productJson(5) + "]");

        var response = graphql(client, validToken("ana"), "{ cart { items { product { id } } } }");

        assertThat(response.getBody()).doesNotContain("errors");
        assertThat(BASKET.received()).hasSize(1);
        assertThat(CATALOG.received()).hasSize(1);
        assertThat(CATALOG.received().getFirst().uri()).isEqualTo("/api/v1/products/by-ids?ids=1%2C2%2C3%2C4%2C5");
    }

    @Test
    void cart_whenSameProductInTwoLines_thenCatalogReceivesItOnce() {
        BASKET.route("/api/v1/cart", 200, cartJson(3, 3));
        CATALOG.route("/api/v1/products/by-ids", 200, "[" + productJson(3) + "]");

        var response = graphql(client, validToken("ana"), "{ cart { items { product { id } } } }");

        assertThat(JsonPath.parse(response.getBody()).<List<String>>read("$.data.cart.items[*].product.id"))
                .containsExactly("3", "3");
        assertThat(CATALOG.received()).hasSize(1);
        assertThat(CATALOG.received().getFirst().uri()).isEqualTo("/api/v1/products/by-ids?ids=3");
    }

    @Test
    void cart_whenCatalogIsDown_thenItemsKeptProductNullAndUpstreamUnavailableError() {
        BASKET.route("/api/v1/cart", 200, cartJson(1, 2));
        CATALOG.fallback(r -> new com.eshop.bff.support.FakeUpstream.Reply(503, "{}"));

        var response = graphql(client, validToken("ana"), "{ cart { total items { productId name product { id } } } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json.<String>read("$.data.cart.total")).isEqualTo("42.00");
        assertThat(json.<List<Object>>read("$.data.cart.items")).hasSize(2);
        assertThat(json.<String>read("$.data.cart.items[0].name")).isEqualTo("Product 1");
        assertThat(json.<Object>read("$.data.cart.items[0].product")).isNull();
        assertThat(json.<Object>read("$.data.cart.items[1].product")).isNull();
        assertThat(json.<List<String>>read("$.errors[*].extensions.code")).contains("UPSTREAM_UNAVAILABLE");
    }

    @Test
    void cart_whenCatalogOmitsAProduct_thenThatLineHasNullProductAndNoError() {
        BASKET.route("/api/v1/cart", 200, cartJson(1, 2, 3));
        CATALOG.route("/api/v1/products/by-ids", 200, "[" + productJson(1) + "," + productJson(3) + "]");

        var response = graphql(client, validToken("ana"), "{ cart { items { product { id } } } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<String>read("$.data.cart.items[0].product.id")).isEqualTo("1");
        assertThat(json.<Object>read("$.data.cart.items[1].product")).isNull();
        assertThat(json.<String>read("$.data.cart.items[2].product.id")).isEqualTo("3");
        assertThat(response.getBody()).doesNotContain("errors");
    }

    @Test
    void cart_whenCatalogIsSlowerThanTimeout_thenProductNullAndUpstreamUnavailable() {
        BASKET.route("/api/v1/cart", 200, cartJson(1));
        CATALOG.route("/api/v1/products/by-ids", 200, "[" + productJson(1) + "]").delayingMillis(1500);

        var response = graphql(client, validToken("ana"), "{ cart { items { product { id } } } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<Object>read("$.data.cart.items[0].product")).isNull();
        assertThat(json.<String>read("$.errors[0].extensions.code")).isEqualTo("UPSTREAM_UNAVAILABLE");
    }

    @Test
    void cart_whenBasketIsDown_thenCartNullErrorAndOtherRootFieldsIntact() {
        BASKET.fallback(r -> new com.eshop.bff.support.FakeUpstream.Reply(500, "{}"));
        CATALOG.route("/api/v1/products/7", 200, productJson(7));

        var response = graphql(client, validToken("ana"), "{ cart { total } product(id: 7) { id } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<Object>read("$.data.cart")).isNull();
        assertThat(json.<String>read("$.data.product.id")).isEqualTo("7");
        assertThat(json.<String>read("$.errors[0].extensions.code")).isEqualTo("UPSTREAM_UNAVAILABLE");
        assertThat(json.<List<String>>read("$.errors[0].path")).containsExactly("cart");
    }

    @Test
    void orders_whenOrderingResponds_thenSummariesAreReturned() {
        ORDERING.route("/api/v1/orders", 200, ORDERS_PAGE_JSON);

        var response = graphql(client, validToken("ana"), "{ orders { id status total currency createdAt } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<String>read("$.data.orders[0].id")).isEqualTo(ORDER_ID);
        assertThat(json.<String>read("$.data.orders[0].status")).isEqualTo("CONFIRMED");
        assertThat(json.<String>read("$.data.orders[0].createdAt")).isEqualTo("2026-12-01T10:00:00Z");
        assertThat(ORDERING.received().getFirst().uri()).isEqualTo("/api/v1/orders?page=0&size=50");
    }

    @Test
    void order_whenExists_thenLinesAndRejectionReasonAreReturned() {
        ORDERING.route("/api/v1/orders/" + ORDER_ID, 200, ORDER_JSON);

        var response = graphql(client, validToken("ana"),
                "{ order(id: \"" + ORDER_ID + "\") { id status rejectionReason total lines { productId name quantity subtotal } } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<String>read("$.data.order.status")).isEqualTo("REJECTED");
        assertThat(json.<String>read("$.data.order.rejectionReason")).isEqualTo("OUT_OF_STOCK");
        assertThat(json.<String>read("$.data.order.lines[0].productId")).isEqualTo("7");
        assertThat(json.<Integer>read("$.data.order.lines[0].quantity")).isEqualTo(2);
    }

    @Test
    void order_whenOrderingSays404_thenNullWithoutError() {
        var response = graphql(client, validToken("ana"), "{ order(id: \"" + ORDER_ID + "\") { id } }");

        assertThat(JsonPath.parse(response.getBody()).<Object>read("$.data.order")).isNull();
        assertThat(response.getBody()).doesNotContain("errors");
    }

    @Test
    void order_whenIdIsNotUuid_thenBadRequestError() {
        var response = graphql(client, validToken("ana"), "{ order(id: \"nope\") { id } }");

        assertThat(JsonPath.parse(response.getBody()).<String>read("$.errors[0].extensions.code")).isEqualTo("BAD_REQUEST");
        assertThat(ORDERING.received()).isEmpty();
    }

    @Test
    void orders_whenOrderingIsDown_thenNullWithErrorAndCartStillResolved() {
        ORDERING.fallback(r -> new com.eshop.bff.support.FakeUpstream.Reply(503, "{}"));
        BASKET.route("/api/v1/cart", 200, cartJson(1));

        var response = graphql(client, validToken("ana"), "{ orders { id } cart { total } }");

        var json = JsonPath.parse(response.getBody());
        assertThat(json.<Object>read("$.data.orders")).isNull();
        assertThat(json.<String>read("$.data.cart.total")).isEqualTo("21.00");
        assertThat(json.<String>read("$.errors[0].extensions.code")).isEqualTo("UPSTREAM_UNAVAILABLE");
    }

    @Test
    void graphql_whenQueryRunsWithToken_thenSameAuthorizationIsForwardedToEveryUpstream() {
        var token = validToken("ana");
        BASKET.route("/api/v1/cart", 200, cartJson(1, 2, 3));
        CATALOG.route("/api/v1/products/by-ids", 200, "[" + productJson(1) + "," + productJson(2) + "," + productJson(3) + "]");
        ORDERING.route("/api/v1/orders", 200, ORDERS_PAGE_JSON);
        CATALOG.route("/api/v1/products", 200, "{\"content\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}");

        graphql(client, token, "{ products { page } cart { items { product { id } } } orders { id } }");

        assertThat(BASKET.received()).isNotEmpty().allSatisfy(r ->
                assertThat(r.headers()).containsEntry("authorization", "Bearer " + token));
        assertThat(ORDERING.received()).isNotEmpty().allSatisfy(r ->
                assertThat(r.headers()).containsEntry("authorization", "Bearer " + token));
        // 1 listado + 1 llamada por ids desde un hilo virtual: las dos con el token del usuario
        assertThat(CATALOG.received()).hasSize(2).allSatisfy(r ->
                assertThat(r.headers()).containsEntry("authorization", "Bearer " + token));
    }
}
