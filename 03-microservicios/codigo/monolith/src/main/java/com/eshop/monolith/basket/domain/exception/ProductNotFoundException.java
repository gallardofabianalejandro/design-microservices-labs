package com.eshop.monolith.basket.domain.exception;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(long productId) {
        super("Producto no encontrado: " + productId);
    }
}
