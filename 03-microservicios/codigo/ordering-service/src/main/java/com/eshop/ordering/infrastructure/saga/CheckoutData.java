package com.eshop.ordering.infrastructure.saga;

import com.eshop.ordering.domain.model.StockLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Lo que la saga del checkout necesita para operar sin volver a leer el pedido ni el carrito. */
public record CheckoutData(UUID orderId, BigDecimal total, String paymentToken, long cartVersion, List<StockLine> lines) {
}
