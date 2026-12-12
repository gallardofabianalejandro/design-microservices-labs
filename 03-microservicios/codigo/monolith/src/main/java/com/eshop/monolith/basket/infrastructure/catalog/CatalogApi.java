package com.eshop.monolith.basket.infrastructure.catalog;

import java.math.BigDecimal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Contrato HTTP de catalog-service que consume el carrito. */
@HttpExchange("/api/v1/products")
interface CatalogApi {

    @GetExchange("/{id}")
    ProductPayload get(@PathVariable long id);

    record ProductPayload(long id, String name, BigDecimal price) {
    }
}
