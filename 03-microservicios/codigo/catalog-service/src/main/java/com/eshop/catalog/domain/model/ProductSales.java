package com.eshop.catalog.domain.model;

/** Un producto con el total de unidades vendidas. */
public record ProductSales(Product product, long units) {
}
