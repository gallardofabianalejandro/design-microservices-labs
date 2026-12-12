package com.eshop.catalog.domain.exception;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(long id) {
        super("Producto no encontrado: " + id);
    }
}
