package com.eshop.monolith.shared.domain.model;

import org.jspecify.annotations.Nullable;

/** Validacion de texto compartida por los modelos del dominio (sin dependencias externas). */
public final class Text {

    private Text() {
    }

    public static String required(@Nullable String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " es obligatorio");
        }
        var text = value.strip();
        if (text.length() > max) {
            throw new IllegalArgumentException(field + " no puede superar " + max + " caracteres");
        }
        return text;
    }
}
