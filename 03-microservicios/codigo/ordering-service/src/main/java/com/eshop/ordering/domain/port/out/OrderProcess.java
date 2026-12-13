package com.eshop.ordering.domain.port.out;

import com.eshop.ordering.domain.model.Order;

/** Arranca el proceso que lleva un pedido PENDING a CONFIRMED o REJECTED. Se llama dentro de la transaccion del checkout. */
public interface OrderProcess {

    void start(Order order, String paymentToken, long cartVersion);
}
