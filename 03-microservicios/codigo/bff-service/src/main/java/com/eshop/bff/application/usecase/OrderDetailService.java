package com.eshop.bff.application.usecase;

import com.eshop.bff.domain.model.OrderDetail;
import com.eshop.bff.domain.model.OrderDetailLine;
import com.eshop.bff.domain.model.ProductResult;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.in.CatalogQueries;
import com.eshop.bff.domain.port.in.OrderDetailQueries;
import com.eshop.bff.domain.port.in.OrderQueries;
import java.util.List;
import java.util.Optional;

/**
 * Composicion de API: el pedido (ordering) mas una sola consulta por ids a catalog. Si catalog cae, el pedido igual se
 * devuelve y se marca {@code partial}: lo comprado es la fuente de verdad, el catalogo solo lo enriquece.
 */
public class OrderDetailService implements OrderDetailQueries {

    private final OrderQueries orders;
    private final CatalogQueries catalog;

    public OrderDetailService(OrderQueries orders, CatalogQueries catalog) {
        this.orders = orders;
        this.catalog = catalog;
    }

    @Override
    public Optional<OrderDetail> detail(String id, UserCredentials credentials) {
        return orders.order(id, credentials).map(order -> {
            var lines = order.lines() == null ? List.<com.eshop.bff.domain.model.OrderLine>of() : order.lines();
            if (lines.isEmpty()) {
                return new OrderDetail(order, List.of(), false);
            }
            var ids = lines.stream().map(l -> l.productId()).distinct().toList();
            var products = catalog.productsByIds(ids, credentials);
            var detailLines = lines.stream()
                    .map(l -> new OrderDetailLine(l, products.getOrDefault(l.productId(), new ProductResult.Unavailable())))
                    .toList();
            boolean partial = detailLines.stream().anyMatch(l -> l.product() instanceof ProductResult.Unavailable);
            return new OrderDetail(order, detailLines, partial);
        });
    }
}
