package com.eshop.bff.domain.model;

import java.util.List;

/** Pedido con el estado actual del catalogo de cada linea; {@code partial} si algun producto no se pudo consultar. */
public record OrderDetail(Order order, List<OrderDetailLine> lines, boolean partial) {

    public OrderDetail {
        lines = List.copyOf(lines);
    }
}
