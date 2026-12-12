package com.eshop.monolith.ordering.domain.exception;

import java.util.UUID;

/** El pedido no existe o es de otro usuario (a proposito no se distingue, para no revelar su existencia). */
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(UUID id) {
        super("El pedido " + id + " no existe");
    }
}
