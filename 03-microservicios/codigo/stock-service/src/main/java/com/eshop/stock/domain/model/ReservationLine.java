package com.eshop.stock.domain.model;

/** Cantidad de un producto dentro de una reserva. */
public record ReservationLine(long productId, int quantity) {

    public ReservationLine {
        if (productId < 1) {
            throw new IllegalArgumentException("productId debe ser positivo");
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity debe ser al menos 1");
        }
    }
}
