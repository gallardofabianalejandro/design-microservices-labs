package com.eshop.ordering.application.usecase;

import com.eshop.ordering.domain.exception.OrderNotFoundException;
import com.eshop.ordering.domain.model.OrderStatus;
import com.eshop.ordering.domain.port.in.OrderLifecycleUseCase;
import com.eshop.ordering.domain.port.out.OrderEvents;
import com.eshop.ordering.domain.port.out.OrderRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderLifecycleUseCaseImpl implements OrderLifecycleUseCase {

    private final OrderRepository orders;
    private final OrderEvents events;

    public OrderLifecycleUseCaseImpl(OrderRepository orders, OrderEvents events) {
        this.orders = orders;
        this.events = events;
    }

    @Override
    @Transactional
    public void confirm(UUID orderId, long cartVersion) {
        var order = orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        if (!order.isPending()) {
            return;
        }
        orders.updateStatus(orderId, OrderStatus.CONFIRMED, null);
        events.orderPlaced(order.confirmed(), cartVersion);
    }

    @Override
    @Transactional
    public void reject(UUID orderId, String reason) {
        var order = orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        if (order.isPending()) {
            orders.updateStatus(orderId, OrderStatus.REJECTED, reason);
        }
    }
}
