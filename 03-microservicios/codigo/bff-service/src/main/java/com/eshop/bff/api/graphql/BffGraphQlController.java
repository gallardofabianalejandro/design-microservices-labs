package com.eshop.bff.api.graphql;

import com.eshop.bff.domain.model.Cart;
import com.eshop.bff.domain.model.CartLine;
import com.eshop.bff.domain.model.Order;
import com.eshop.bff.domain.model.Paged;
import com.eshop.bff.domain.model.Product;
import com.eshop.bff.domain.model.ProductResult;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.in.CartQueries;
import com.eshop.bff.domain.port.in.CatalogQueries;
import com.eshop.bff.domain.port.in.OrderQueries;
import graphql.GraphQLContext;
import graphql.execution.DataFetcherResult;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/** Adaptador GraphQL de solo lectura: delega todo en los casos de uso. */
@Controller
class BffGraphQlController {

    private final CatalogQueries catalog;
    private final CartQueries cart;
    private final OrderQueries orders;

    BffGraphQlController(CatalogQueries catalog, CartQueries cart, OrderQueries orders) {
        this.catalog = catalog;
        this.cart = cart;
        this.orders = orders;
    }

    @QueryMapping
    Paged<Product> products(@Argument int page, @Argument int size, @ContextValue UserCredentials credentials) {
        return catalog.products(page, size, credentials);
    }

    @QueryMapping
    @Nullable Product product(@Argument String id, @ContextValue UserCredentials credentials) {
        return catalog.product(id, credentials).orElse(null);
    }

    @QueryMapping
    Cart cart(@ContextValue UserCredentials credentials) {
        return cart.cart(credentials);
    }

    @QueryMapping
    List<Order> orders(@ContextValue UserCredentials credentials) {
        return orders.orders(credentials);
    }

    @QueryMapping
    @Nullable Order order(@Argument String id, @ContextValue UserCredentials credentials) {
        return orders.order(id, credentials).orElse(null);
    }

    /** Una sola resolucion por consulta para todas las lineas de todos los carritos pedidos (sin N+1). */
    @BatchMapping(typeName = "CartItem", field = "product")
    Map<CartLine, DataFetcherResult<@Nullable Product>> product(List<CartLine> lines, GraphQLContext context) {
        UserCredentials credentials = Objects.requireNonNull(context.get(AuthorizationContextInterceptor.CREDENTIALS));
        var ids = lines.stream().map(CartLine::productId).distinct().toList();
        var results = catalog.productsByIds(ids, credentials);
        var byLine = new LinkedHashMap<CartLine, DataFetcherResult<@Nullable Product>>();
        for (CartLine line : lines) {
            byLine.put(line, toField(line, results.get(line.productId())));
        }
        return byLine;
    }

    private static DataFetcherResult<@Nullable Product> toField(CartLine line, @Nullable ProductResult result) {
        ProductResult resolved = result == null ? new ProductResult.Unavailable() : result;
        return switch (resolved) {
            case ProductResult.Found found -> DataFetcherResult.<@Nullable Product>newResult().data(found.product()).build();
            case ProductResult.Missing missing -> DataFetcherResult.<@Nullable Product>newResult().data(null).build();
            case ProductResult.Unavailable unavailable -> DataFetcherResult.<@Nullable Product>newResult()
                    .data(null)
                    .error(GraphQlErrors.upstreamUnavailable("catalog", Map.of("productId", line.productId())))
                    .build();
        };
    }
}
