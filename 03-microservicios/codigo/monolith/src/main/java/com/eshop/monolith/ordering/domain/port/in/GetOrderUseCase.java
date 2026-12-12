package com.eshop.monolith.ordering.domain.port.in;

import com.eshop.monolith.ordering.domain.model.Order;
import java.util.UUID;

public interface GetOrderUseCase {

    Order getOrder(String userName, UUID orderId);
}
