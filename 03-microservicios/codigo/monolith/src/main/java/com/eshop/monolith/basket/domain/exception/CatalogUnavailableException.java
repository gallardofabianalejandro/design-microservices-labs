package com.eshop.monolith.basket.domain.exception;

/** El catalogo no respondio a tiempo o esta caido: el cliente puede reintentar mas tarde. */
public class CatalogUnavailableException extends RuntimeException {

    public CatalogUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public CatalogUnavailableException(String message) {
        super(message);
    }
}
