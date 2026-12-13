package com.eshop.stock.domain.exception;

/** El producto no tiene registro de stock. */
public class StockItemNotFoundException extends RuntimeException {

    public StockItemNotFoundException(long productId) {
        super("No hay stock registrado para el producto " + productId);
    }
}
