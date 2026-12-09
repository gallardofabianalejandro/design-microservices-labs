package com.eshop.monolith.catalog.domain.port.in;

import com.eshop.monolith.catalog.domain.model.Product;
import com.eshop.monolith.shared.domain.model.Paged;

public interface ListProductsUseCase {

    /** Catalogo ordenado por id, paginado ({@code page} desde 0). */
    Paged<Product> listProducts(int page, int size);
}
