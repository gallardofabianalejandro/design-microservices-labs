package com.eshop.bff.domain.port.in;

import com.eshop.bff.domain.model.Cart;
import com.eshop.bff.domain.model.UserCredentials;

public interface CartQueries {

    Cart cart(UserCredentials credentials);
}
