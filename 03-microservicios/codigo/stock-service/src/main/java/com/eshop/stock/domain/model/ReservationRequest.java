package com.eshop.stock.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** Pedido de reserva ya normalizado: lineas del mismo producto sumadas y ordenadas por producto. */
public record ReservationRequest(UUID orderId, String idempotencyKey, List<ReservationLine> lines) {

    public ReservationRequest {
        Objects.requireNonNull(orderId, "orderId es obligatorio");
        idempotencyKey = Text.required(idempotencyKey, "idempotencyKey", 200);
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("lines no puede estar vacio");
        }
        lines = lines.stream()
                .collect(Collectors.toMap(ReservationLine::productId, ReservationLine::quantity, Math::addExact))
                .entrySet().stream()
                .map(e -> new ReservationLine(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(ReservationLine::productId))
                .toList();
    }

    /** Huella del contenido (sin la clave): detecta la misma clave usada con otro cuerpo. */
    public String fingerprint() {
        var canonical = orderId + lines.stream()
                .map(l -> l.productId() + "x" + l.quantity())
                .collect(Collectors.joining(",", "|", ""));
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
