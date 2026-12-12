package com.eshop.monolith.basket.infrastructure.catalog;

import com.eshop.monolith.basket.domain.exception.CatalogUnavailableException;
import com.eshop.monolith.basket.domain.exception.ProductNotFoundException;
import com.eshop.monolith.basket.domain.model.CatalogProduct;
import com.eshop.monolith.basket.domain.port.out.ProductCatalog;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

/**
 * Consulta el catalogo por HTTP. Es un GET (idempotente), asi que se puede reintentar; si el catalogo sigue fallando
 * el circuito se abre y se responde de inmediato CatalogUnavailableException en vez de colgar al usuario.
 */
@Component
class CatalogHttpAdapter implements ProductCatalog {

    private final CatalogApi api;

    CatalogHttpAdapter(CatalogApi api) {
        this.api = api;
    }

    @Override
    @Retry(name = "catalog")
    @CircuitBreaker(name = "catalog", fallbackMethod = "circuitOpen")
    public CatalogProduct find(long productId) {
        try {
            var payload = api.get(productId);
            return new CatalogProduct(payload.id(), payload.name(), payload.price());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new ProductNotFoundException(productId);
            }
            throw new CatalogUnavailableException("El catalogo rechazo la consulta: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            throw new CatalogUnavailableException("El catalogo no responde", e);
        }
    }

    @SuppressWarnings("unused")
    private CatalogProduct circuitOpen(long productId, CallNotPermittedException e) {
        throw new CatalogUnavailableException("Catalogo en pausa: demasiados fallos seguidos", e);
    }
}
