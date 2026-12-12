package com.eshop.monolith.ordering.infrastructure.basket;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Donde esta el carrito (app.ordering.basket.url). */
@ConfigurationProperties(prefix = "app.ordering.basket")
public record BasketClientProperties(String url) {
}
