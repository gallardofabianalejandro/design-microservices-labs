package com.eshop.ordering.domain.model;

/** Estado del pedido: nace PENDING y la saga del checkout lo deja CONFIRMED (cobrado y con stock) o REJECTED. */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    REJECTED
}
