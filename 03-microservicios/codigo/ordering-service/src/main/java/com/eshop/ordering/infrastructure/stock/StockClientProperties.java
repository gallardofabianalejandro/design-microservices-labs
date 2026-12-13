package com.eshop.ordering.infrastructure.stock;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Donde esta el inventario (app.ordering.stock.url). */
@ConfigurationProperties(prefix = "app.ordering.stock")
public record StockClientProperties(String url) {
}
