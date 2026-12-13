package com.eshop.ordering.domain.exception;

/** Sin stock para algun producto del pedido: fallo de negocio, no se reintenta. */
public class OutOfStockException extends RuntimeException {

    public OutOfStockException(String message) {
        super(message);
    }
}
