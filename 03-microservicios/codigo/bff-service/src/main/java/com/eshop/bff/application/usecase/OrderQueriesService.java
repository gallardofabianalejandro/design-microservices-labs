package com.eshop.bff.application.usecase;

import com.eshop.bff.domain.exception.InvalidQueryArgumentException;
import com.eshop.bff.domain.model.Order;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.in.OrderQueries;
import com.eshop.bff.domain.port.out.OrderingClient;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class OrderQueriesService implements OrderQueries {

    private final OrderingClient ordering;
    private final int pageSize;

    public OrderQueriesService(OrderingClient ordering, int pageSize) {
        this.ordering = ordering;
        this.pageSize = pageSize;
    }

    @Override
    public List<Order> orders(UserCredentials credentials) {
        return ordering.list(pageSize, credentials);
    }

    @Override
    public Optional<Order> order(String id, UserCredentials credentials) {
        return ordering.find(parseId(id), credentials);
    }

    private static UUID parseId(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new InvalidQueryArgumentException("El id del pedido debe ser un UUID");
        }
    }
}
