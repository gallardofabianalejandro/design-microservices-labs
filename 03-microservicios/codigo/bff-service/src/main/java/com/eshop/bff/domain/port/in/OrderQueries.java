package com.eshop.bff.domain.port.in;

import com.eshop.bff.domain.model.Order;
import com.eshop.bff.domain.model.UserCredentials;
import java.util.List;
import java.util.Optional;

public interface OrderQueries {

    List<Order> orders(UserCredentials credentials);

    /** @param id texto del ID GraphQL; debe ser un UUID */
    Optional<Order> order(String id, UserCredentials credentials);
}
