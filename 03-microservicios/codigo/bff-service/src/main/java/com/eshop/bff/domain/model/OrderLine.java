package com.eshop.bff.domain.model;

public record OrderLine(long productId, String name, String unitPrice, int quantity, String subtotal) {
}
