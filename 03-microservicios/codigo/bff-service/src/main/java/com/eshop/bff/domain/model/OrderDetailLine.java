package com.eshop.bff.domain.model;

/** La linea tal como se compro (snapshot de ordering) y lo que catalog dice hoy del producto. */
public record OrderDetailLine(OrderLine line, ProductResult product) {
}
