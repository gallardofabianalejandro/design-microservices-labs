package com.eshop.bff.domain.port.out;

import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Order;
import com.eshop.bff.domain.model.UserCredentials;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderingClient {

    /** Primera pagina de pedidos del usuario, sin lineas. @throws UpstreamUnavailableException si ordering no responde */
    List<Order> list(int size, UserCredentials credentials);

    /** Vacio si el pedido no existe para ese usuario. @throws UpstreamUnavailableException si ordering no responde */
    Optional<Order> find(UUID id, UserCredentials credentials);
}
