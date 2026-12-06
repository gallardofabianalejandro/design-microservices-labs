package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.model.ShippingAddress;

public interface CheckoutUseCase {

    Order checkout(String userName, ShippingAddress address);
}
