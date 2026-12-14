package com.eshop.bff.infrastructure.ordering;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Contrato HTTP de ordering-service que consume el BFF (solo lectura). */
@HttpExchange("/api/v1/orders")
public interface OrderingApi {

    @GetExchange
    PagePayload list(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestParam("page") int page, @RequestParam("size") int size);

    @GetExchange("/{id}")
    OrderPayload get(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable("id") UUID id);

    record PagePayload(List<SummaryPayload> content) {
    }

    record SummaryPayload(UUID id, String total, String currency, String status, Instant createdAt) {
    }

    record OrderPayload(UUID id, List<ItemPayload> items, String total, String currency, String status,
            Instant createdAt, @Nullable String rejectionReason) {
    }

    record ItemPayload(long productId, String name, String unitPrice, int quantity, String subtotal) {
    }
}
