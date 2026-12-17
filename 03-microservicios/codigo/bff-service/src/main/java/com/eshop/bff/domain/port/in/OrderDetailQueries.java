package com.eshop.bff.domain.port.in;

import com.eshop.bff.domain.model.OrderDetail;
import com.eshop.bff.domain.model.UserCredentials;
import java.util.Optional;

public interface OrderDetailQueries {

    /** @param id debe ser un UUID; vacio si el pedido no existe */
    Optional<OrderDetail> detail(String id, UserCredentials credentials);
}
