package com.eshop.bff.infrastructure.ordering;

import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Order;
import com.eshop.bff.domain.model.OrderLine;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.out.OrderingClient;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

@Component
class OrderingHttpAdapter implements OrderingClient {

    private static final String UPSTREAM = "ordering";

    private final OrderingApi api;

    OrderingHttpAdapter(OrderingApi api) {
        this.api = api;
    }

    @Override
    public List<Order> list(int size, UserCredentials credentials) {
        try {
            return api.list(credentials.authorization(), 0, size).content().stream()
                    .map(s -> new Order(s.id(), s.status(), null, s.total(), s.currency(), s.createdAt(), null))
                    .toList();
        } catch (RestClientException e) {
            throw new UpstreamUnavailableException(UPSTREAM, e);
        }
    }

    @Override
    public Optional<Order> find(UUID id, UserCredentials credentials) {
        try {
            var o = api.get(credentials.authorization(), id);
            var lines = o.items().stream()
                    .map(i -> new OrderLine(i.productId(), i.name(), i.unitPrice(), i.quantity(), i.subtotal()))
                    .toList();
            return Optional.of(new Order(o.id(), o.status(), o.rejectionReason(), o.total(), o.currency(),
                    o.createdAt(), lines));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new UpstreamUnavailableException(UPSTREAM, e);
        }
    }
}
