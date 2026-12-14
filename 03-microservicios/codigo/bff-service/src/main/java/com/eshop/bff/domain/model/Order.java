package com.eshop.bff.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** {@code lines} es null en el listado: ordering solo trae el detalle en la consulta por id. */
public record Order(UUID id, String status, @Nullable String rejectionReason, String total, String currency,
        Instant createdAt, @Nullable List<OrderLine> lines) {

    public Order {
        lines = lines == null ? null : List.copyOf(lines);
    }
}
