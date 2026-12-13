package com.eshop.ordering.domain.port.out;

import com.eshop.ordering.domain.model.CartSnapshot;

/** El carrito del usuario autenticado, que vive en otro servicio. */
public interface CartClient {

    /** @throws com.eshop.ordering.domain.exception.CartUnavailableException si el carrito no responde */
    CartSnapshot current();

}
