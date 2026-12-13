package com.eshop.stock.domain.model;

/** Resultado de pedir una reserva: se creo ahora o ya existia (reintento). */
public sealed interface ReserveOutcome {

    Reservation reservation();

    record Created(Reservation reservation) implements ReserveOutcome { }

    record Replayed(Reservation reservation) implements ReserveOutcome { }
}
