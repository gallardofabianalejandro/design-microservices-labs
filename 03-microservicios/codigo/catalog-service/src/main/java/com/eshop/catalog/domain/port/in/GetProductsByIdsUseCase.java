package com.eshop.catalog.domain.port.in;

import com.eshop.catalog.domain.model.Product;
import java.util.Collection;
import java.util.List;

/** Varios productos por id en una sola consulta; los ids inexistentes se omiten. Lo usan el BFF y el carrito. */
public interface GetProductsByIdsUseCase {

    int MAX_IDS = 100;

    List<Product> getProducts(Collection<Long> ids);
}
