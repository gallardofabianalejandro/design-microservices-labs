package com.eshop.bff.infrastructure.basket;

import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Contrato HTTP de basket-service que consume el BFF. */
@HttpExchange("/api/v1/cart")
public interface BasketApi {

    @GetExchange
    CartPayload get(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);

    record CartPayload(List<LinePayload> items, String total, String currency, long version) {
    }

    record LinePayload(long productId, String name, String unitPrice, int quantity, String subtotal) {
    }
}
