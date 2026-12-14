package com.eshop.bff.domain.model;

import java.util.List;

public record Cart(List<CartLine> items, String total, String currency, long version) {

    public Cart {
        items = List.copyOf(items);
    }
}
