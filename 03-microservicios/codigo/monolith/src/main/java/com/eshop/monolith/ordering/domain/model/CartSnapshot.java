package com.eshop.monolith.ordering.domain.model;

import java.math.BigDecimal;
import java.util.List;

/** Lo que el checkout lee del carrito (que vive en basket-service): las lineas y la version para vaciarlo despues. */
public record CartSnapshot(List<OrderLine> lines, long version) {

    public CartSnapshot {
        lines = List.copyOf(lines);
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public BigDecimal total() {
        return lines.stream().map(OrderLine::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
