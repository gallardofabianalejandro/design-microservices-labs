package com.eshop.monolith.basket.api.rest;

/** Falta el header If-Match en una operacion que lo exige (428). */
class PreconditionRequiredException extends RuntimeException {

    PreconditionRequiredException() {
        super("Falta el header If-Match con la version del carrito que se leyo");
    }
}
