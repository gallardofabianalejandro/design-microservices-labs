package com.eshop.monolith.basket.api.rest;

/** ETag y If-Match del carrito: el valor es la version entre comillas dobles. */
final class ETags {

    private ETags() {}

    static String of(long version) {
        return "\"" + version + "\"";
    }

    /** Acepta tambien la forma debil (W/"3"). Un valor que no sea una version es una peticion invalida. */
    static long parseVersion(String ifMatch) {
        var value = ifMatch.strip();
        if (value.startsWith("W/")) {
            value = value.substring(2);
        }
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new InvalidPreconditionException("El header If-Match no es una version valida: " + ifMatch);
        }
    }
}
