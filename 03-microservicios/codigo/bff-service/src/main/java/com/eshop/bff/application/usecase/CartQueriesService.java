package com.eshop.bff.application.usecase;

import com.eshop.bff.domain.model.Cart;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.in.CartQueries;
import com.eshop.bff.domain.port.out.BasketClient;

public class CartQueriesService implements CartQueries {

    private final BasketClient basket;

    public CartQueriesService(BasketClient basket) {
        this.basket = basket;
    }

    @Override
    public Cart cart(UserCredentials credentials) {
        return basket.cart(credentials);
    }
}
