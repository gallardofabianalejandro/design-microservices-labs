package com.eshop.bff.infrastructure.catalog;

import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Paged;
import com.eshop.bff.domain.model.Product;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.out.CatalogClient;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

@Component
class CatalogHttpAdapter implements CatalogClient {

    private static final String UPSTREAM = "catalog";

    private final CatalogApi api;

    CatalogHttpAdapter(CatalogApi api) {
        this.api = api;
    }

    @Override
    public Paged<Product> list(int page, int size, UserCredentials credentials) {
        try {
            var payload = api.list(credentials.authorization(), page, size);
            return new Paged<>(payload.content().stream().map(CatalogHttpAdapter::toDomain).toList(),
                    payload.page(), payload.size(), payload.totalElements());
        } catch (RestClientException e) {
            throw new UpstreamUnavailableException(UPSTREAM, e);
        }
    }

    @Override
    public Optional<Product> find(long id, UserCredentials credentials) {
        try {
            return Optional.of(toDomain(api.get(credentials.authorization(), id)));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new UpstreamUnavailableException(UPSTREAM, e);
        }
    }

    @Override
    public java.util.List<Product> findByIds(java.util.Collection<Long> ids, UserCredentials credentials) {
        try {
            var csv = ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
            return api.byIds(credentials.authorization(), csv).stream().map(CatalogHttpAdapter::toDomain).toList();
        } catch (RestClientException e) {
            throw new UpstreamUnavailableException(UPSTREAM, e);
        }
    }

    private static Product toDomain(CatalogApi.ProductPayload p) {
        return new Product(p.id(), p.name(), p.description(), p.price(), p.currency(), p.imageUrl());
    }
}
