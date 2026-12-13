package com.eshop.stock.domain.model;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Reserva de stock de un pedido, con la clave y la huella con que se pidio. */
public record Reservation(
        UUID id,
        UUID orderId,
        ReservationStatus status,
        List<ReservationLine> lines,
        String idempotencyKey,
        String requestHash) {

    public Reservation {
        lines = List.copyOf(lines);
    }

    /** El id deriva del pedido: reintentar la misma reserva produce siempre el mismo id. */
    public static Reservation reserved(ReservationRequest request) {
        var id = UUID.nameUUIDFromBytes(("reservation:" + request.orderId()).getBytes(StandardCharsets.UTF_8));
        return new Reservation(id, request.orderId(), ReservationStatus.RESERVED, request.lines(),
                request.idempotencyKey(), request.fingerprint());
    }
}
