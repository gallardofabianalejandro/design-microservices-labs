package com.eshop.stock.api.response;

import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReservationStatus;
import java.util.UUID;

public record ReservationResponse(UUID reservationId, UUID orderId, ReservationStatus status) {

    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(reservation.id(), reservation.orderId(), reservation.status());
    }
}
