package com.eshop.stock.api.request;

import com.eshop.stock.domain.model.ReservationLine;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record ReservationLineRequest(@Min(1) long productId, @Min(1) @Max(100_000) int quantity) {

    ReservationLine toDomain() {
        return new ReservationLine(productId, quantity);
    }
}
