package com.eshop.ordering.infrastructure.stock;

import com.eshop.ordering.domain.exception.OutOfStockException;
import com.eshop.ordering.domain.model.StockLine;
import com.eshop.ordering.domain.port.out.StockClient;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

/** 409 del inventario = sin stock (negocio); cualquier otro error sale tal cual y la saga lo trata como transitorio. */
@Component
@ConditionalOnProperty(prefix = "app.clients.stock", name = "transport", havingValue = "rest", matchIfMissing = true)
class StockHttpAdapter implements StockClient {

    private final StockApi api;

    StockHttpAdapter(StockApi api) {
        this.api = api;
    }

    @Override
    public void reserve(UUID orderId, List<StockLine> lines, String idempotencyKey) {
        var payload = new StockApi.ReservePayload(orderId,
                lines.stream().map(l -> new StockApi.LinePayload(l.productId(), l.quantity())).toList());
        try {
            api.reserve(idempotencyKey, payload);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.CONFLICT)) {
                throw new OutOfStockException("Sin stock suficiente para el pedido");
            }
            throw e;
        }
    }

    @Override
    public void release(UUID orderId) {
        api.release(orderId);
    }

    @Override
    public void commit(UUID orderId) {
        api.commit(orderId);
    }
}
