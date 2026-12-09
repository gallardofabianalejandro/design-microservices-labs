package com.eshop.monolith.application.usecase;

import com.eshop.monolith.domain.exception.EmptyCartException;
import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.model.ShippingAddress;
import com.eshop.monolith.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.domain.port.in.ListOrdersUseCase;
import com.eshop.monolith.domain.port.out.CartRepository;
import com.eshop.monolith.domain.port.out.OrderRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutUseCaseImpl implements CheckoutUseCase, ListOrdersUseCase {

    private final CartRepository carts;
    private final OrderRepository orders;

    public CheckoutUseCaseImpl(CartRepository carts, OrderRepository orders) {
        this.carts = carts;
        this.orders = orders;
    }

    @Override
    @Transactional
    public Order checkout(String userName, ShippingAddress address) {
        var cart = carts.findByUserName(userName).orElseThrow(() -> new EmptyCartException(userName));
        var order = orders.save(Order.place(cart, address));
        carts.deleteByUserName(userName);
        return order;
    }

    @Override
    public List<Order> listOrders(String userName) {
        return orders.findByUserName(userName);
    }
}
