package com.eshop.stock.domain.model;

/** Unidades disponibles de un producto. */
public record StockLevel(long productId, int available) {

    public StockLevel {
        if (available < 0) {
            throw new IllegalArgumentException("available no puede ser negativo");
        }
    }
}
