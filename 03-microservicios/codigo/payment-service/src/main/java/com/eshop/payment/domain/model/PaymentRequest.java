package com.eshop.payment.domain.model;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;

/** Pedido de cobro ya validado. El token de pago nunca sale en toString. */
public record PaymentRequest(UUID orderId, BigDecimal amount, String currency, String paymentToken) {

    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");

    public PaymentRequest {
        if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("El monto debe ser positivo y con hasta 2 decimales");
        }
        if (!CURRENCY.matcher(currency).matches()) {
            throw new IllegalArgumentException("La moneda debe ser un codigo ISO de 3 letras mayusculas");
        }
        if (paymentToken.isBlank()) {
            throw new IllegalArgumentException("Falta el token de pago");
        }
    }

    /** Huella del contenido con cada campo precedido por su largo; el monto se normaliza a 2 decimales. */
    public String fingerprint() {
        var canonical = String.join("|", field(orderId.toString()), field(amount.setScale(2).toPlainString()),
                field(currency), field(paymentToken));
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static String field(String value) {
        return value.length() + ":" + value;
    }

    @Override
    public String toString() {
        return "PaymentRequest[orderId=" + orderId + ", amount=" + amount + ", currency=" + currency + "]";
    }
}
