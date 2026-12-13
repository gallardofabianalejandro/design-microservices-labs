package com.eshop.ordering.infrastructure.stock;

import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/** Contrato HTTP de stock-service que consume la saga del checkout. */
@HttpExchange("/api/v1/reservations")
interface StockApi {

    @PostExchange
    void reserve(@RequestHeader("Idempotency-Key") String idempotencyKey, @RequestBody ReservePayload body);

    @PostExchange("/{orderId}/release")
    void release(@PathVariable UUID orderId);

    @PostExchange("/{orderId}/commit")
    void commit(@PathVariable UUID orderId);

    record ReservePayload(UUID orderId, List<LinePayload> lines) {
    }

    record LinePayload(long productId, int quantity) {
    }
}
