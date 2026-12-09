package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.Order;
import java.util.UUID;

public interface GetOrderUseCase {

    Order getOrder(String userName, UUID orderId);
}
