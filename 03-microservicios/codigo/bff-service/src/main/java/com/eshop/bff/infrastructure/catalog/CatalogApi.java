package com.eshop.bff.infrastructure.catalog;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Contrato HTTP de catalog-service que consume el BFF. */
@HttpExchange("/api/v1/products")
public interface CatalogApi {

    @GetExchange
    PagePayload list(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestParam("page") int page, @RequestParam("size") int size);

    @GetExchange("/by-ids")
    List<ProductPayload> byIds(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestParam("ids") String ids);

    @GetExchange("/{id}")
    ProductPayload get(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @PathVariable("id") long id);

    record PagePayload(List<ProductPayload> content, int page, int size, long totalElements) {
    }

    record ProductPayload(long id, String name, @Nullable String description, String price, String currency,
            @Nullable String imageUrl) {
    }
}
