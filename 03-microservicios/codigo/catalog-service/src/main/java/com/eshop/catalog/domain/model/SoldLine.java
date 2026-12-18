package com.eshop.catalog.domain.model;

/** Unidades de un producto en un pedido confirmado. */
public record SoldLine(long productId, int quantity) {
}
