package com.eshop.stock.domain.model;

/** Ciclo de vida de una reserva: solo RESERVED puede pasar a RELEASED o COMMITTED. */
public enum ReservationStatus {
    RESERVED,
    RELEASED,
    COMMITTED
}
