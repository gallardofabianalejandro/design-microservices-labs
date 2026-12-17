package com.eshop.bff.infrastructure;

import static com.eshop.bff.support.BffTestSupport.CATALOG;
import static com.eshop.bff.support.BffTestSupport.ORDERING;
import static com.eshop.bff.support.BffTestSupport.productJson;
import static com.eshop.bff.support.BffTestSupport.validToken;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class BffOrderDetailIntegrationTest extends BffIntegrationSupport {

    private static final String ORDER_ID = "0b0e6c1e-5f6e-4a43-9a3e-1c1f3f0b9a11";
    private static final String ORDER_JSON = "{\"id\":\"" + ORDER_ID + "\",\"items\":["
            + "{\"productId\":1,\"name\":\"Product 1\",\"unitPrice\":\"10.00\",\"quantity\":2,\"subtotal\":\"20.00\"},"
            + "{\"productId\":2,\"name\":\"Product 2\",\"unitPrice\":\"5.00\",\"quantity\":1,\"subtotal\":\"5.00\"}],"
            + "\"total\":\"25.00\",\"currency\":\"USD\",\"status\":\"CONFIRMED\",\"createdAt\":\"2026-12-01T10:00:00Z\"}";

    private ResponseEntity<String> get(String path, String token) {
        return client.get().uri(path).headers(h -> {
            if (token != null) {
                h.setBearerAuth(token);
            }
        }).exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).body(new String(res.getBody().readAllBytes())));
    }

    @Test
    void detail_whenOrderAndProductsExist_thenComposesThemWithASingleCatalogCall() {
        ORDERING.route("/api/v1/orders/" + ORDER_ID, 200, ORDER_JSON);
        CATALOG.route("/api/v1/products/by-ids", 200, "[" + productJson(1) + "," + productJson(2) + "]");

        var response = get("/api/v1/orders/" + ORDER_ID + "/detail", validToken("ana"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        var json = JsonPath.parse(response.getBody());
        assertThat(json.<String>read("$.id")).isEqualTo(ORDER_ID);
        assertThat(json.<String>read("$.total")).isEqualTo("25.00");
        assertThat(json.<Boolean>read("$.partial")).isFalse();
        assertThat(json.<String>read("$.lines[0].name")).isEqualTo("Product 1");
        assertThat(json.<String>read("$.lines[0].catalog.status")).isEqualTo("FOUND");
        assertThat(json.<String>read("$.lines[1].catalog.status")).isEqualTo("FOUND");
        assertThat(CATALOG.received()).hasSize(1);
        assertThat(ORDERING.received()).hasSize(1);
    }

    @Test
    void detail_whenCatalogIsDown_thenOrderComesBackPartialWithoutFailing() {
        ORDERING.route("/api/v1/orders/" + ORDER_ID, 200, ORDER_JSON);
        CATALOG.fallback(r -> new com.eshop.bff.support.FakeUpstream.Reply(503, "{}"));

        var response = get("/api/v1/orders/" + ORDER_ID + "/detail", validToken("ana"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        var json = JsonPath.parse(response.getBody());
        assertThat(json.<Boolean>read("$.partial")).isTrue();
        assertThat(json.<String>read("$.lines[0].catalog.status")).isEqualTo("UNAVAILABLE");
        assertThat(json.<String>read("$.total")).isEqualTo("25.00");
    }

    @Test
    void detail_whenOrderingSays404_thenNotFoundAndCatalogIsNotCalled() {
        var response = get("/api/v1/orders/" + ORDER_ID + "/detail", validToken("ana"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(CATALOG.received()).isEmpty();
    }

    @Test
    void detail_whenIdIsNotAUuid_thenBadRequest() {
        var response = get("/api/v1/orders/abc/detail", validToken("ana"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ORDERING.received()).isEmpty();
    }

    @Test
    void detail_whenNoToken_thenUnauthorized() {
        assertThat(get("/api/v1/orders/" + ORDER_ID + "/detail", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
