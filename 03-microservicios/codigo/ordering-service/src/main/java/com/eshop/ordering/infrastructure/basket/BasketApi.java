package com.eshop.ordering.infrastructure.basket;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Contrato HTTP de basket-service que consume el checkout. */
@HttpExchange("/api/v1/cart")
interface BasketApi {

    @GetExchange
    CartPayload get();

    record CartPayload(List<LinePayload> items, long version) {
    }

    record LinePayload(long productId, String name, BigDecimal unitPrice, int quantity) {
    }
}
