package com.eshop.bff.domain.port.out;

import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Cart;
import com.eshop.bff.domain.model.UserCredentials;

public interface BasketClient {

    /** Carrito del usuario del token. @throws UpstreamUnavailableException si basket no responde */
    Cart cart(UserCredentials credentials);
}
