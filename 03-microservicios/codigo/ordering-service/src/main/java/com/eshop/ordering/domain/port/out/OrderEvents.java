package com.eshop.ordering.domain.port.out;

import com.eshop.ordering.domain.model.Order;

/** Hechos del pedido que otros servicios necesitan. Se llama dentro de la transaccion del checkout. */
public interface OrderEvents {

    /** @param cartVersion version del carrito con la que se armo el pedido, para que el carrito no vacie cambios posteriores */
    void orderPlaced(Order order, long cartVersion);
}
