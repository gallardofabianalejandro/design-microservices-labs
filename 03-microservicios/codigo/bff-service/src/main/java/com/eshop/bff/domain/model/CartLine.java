package com.eshop.bff.domain.model;

public record CartLine(long productId, String name, String unitPrice, int quantity, String subtotal) {
}
