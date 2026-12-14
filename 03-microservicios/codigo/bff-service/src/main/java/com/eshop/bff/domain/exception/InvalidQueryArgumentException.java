package com.eshop.bff.domain.exception;

/** Argumento de consulta invalido (id mal formado, tamano de pagina fuera de rango). */
public class InvalidQueryArgumentException extends RuntimeException {

    public InvalidQueryArgumentException(String message) {
        super(message);
    }
}
