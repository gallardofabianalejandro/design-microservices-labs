package com.eshop.ordering.domain.port.out;

import com.eshop.ordering.domain.model.StockLine;
import java.util.List;
import java.util.UUID;

/** Inventario en otro servicio. Todas las operaciones son idempotentes: reintentarlas no repite el efecto. */
public interface StockClient {

    /** @throws com.eshop.ordering.domain.exception.OutOfStockException si algun producto no alcanza */
    void reserve(UUID orderId, List<StockLine> lines, String idempotencyKey);

    void release(UUID orderId);

    void commit(UUID orderId);
}
