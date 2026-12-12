package com.eshop.ordering.domain.port.out;

import com.eshop.ordering.domain.model.CartSnapshot;

/** El carrito del usuario autenticado, que vive en otro servicio. */
public interface CartClient {

    /** @throws com.eshop.ordering.domain.exception.CartUnavailableException si el carrito no responde */
    CartSnapshot current();

    /**
     * Vacia el carrito solo si sigue en esa version.
     *
     * @throws com.eshop.ordering.domain.exception.CartChangedException si ya cambio
     * @throws com.eshop.ordering.domain.exception.CartUnavailableException si no responde
     */
    void clear(long version);
}
