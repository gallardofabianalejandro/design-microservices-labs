package com.eshop.monolith.basket.infrastructure.catalog;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Donde esta el catalogo (app.basket.catalog.url). */
@ConfigurationProperties(prefix = "app.basket.catalog")
public record CatalogClientProperties(String url) {
}
