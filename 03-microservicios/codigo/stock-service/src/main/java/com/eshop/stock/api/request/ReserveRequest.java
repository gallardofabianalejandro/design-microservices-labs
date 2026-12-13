package com.eshop.stock.api.request;

import com.eshop.stock.domain.model.ReservationRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ReserveRequest(
        @NotNull UUID orderId,
        @NotEmpty @Size(max = 100) List<@NotNull @Valid ReservationLineRequest> lines) {

    public ReservationRequest toDomain(String idempotencyKey) {
        return new ReservationRequest(orderId, idempotencyKey, lines.stream().map(ReservationLineRequest::toDomain).toList());
    }
}
