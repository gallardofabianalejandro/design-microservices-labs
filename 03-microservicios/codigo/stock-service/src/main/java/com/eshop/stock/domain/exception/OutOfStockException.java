package com.eshop.stock.domain.exception;

/** Algun producto no tiene unidades suficientes; la reserva no se hizo. */
public class OutOfStockException extends RuntimeException {

    private final long productId;

    public OutOfStockException(long productId) {
        super("Stock insuficiente para el producto " + productId);
        this.productId = productId;
    }

    public long productId() {
        return productId;
    }
}
