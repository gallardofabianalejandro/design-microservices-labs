package com.eshop.bff.infrastructure.basket;

import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Cart;
import com.eshop.bff.domain.model.CartLine;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.out.BasketClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
class BasketHttpAdapter implements BasketClient {

    private final BasketApi api;

    BasketHttpAdapter(BasketApi api) {
        this.api = api;
    }

    @Override
    public Cart cart(UserCredentials credentials) {
        try {
            var payload = api.get(credentials.authorization());
            var lines = payload.items().stream()
                    .map(l -> new CartLine(l.productId(), l.name(), l.unitPrice(), l.quantity(), l.subtotal()))
                    .toList();
            return new Cart(lines, payload.total(), payload.currency(), payload.version());
        } catch (RestClientException e) {
            throw new UpstreamUnavailableException("basket", e);
        }
    }
}
