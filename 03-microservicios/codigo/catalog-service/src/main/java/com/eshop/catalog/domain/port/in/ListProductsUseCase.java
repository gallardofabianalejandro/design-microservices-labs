package com.eshop.catalog.domain.port.in;

import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.model.Paged;

public interface ListProductsUseCase {

    /** Catalogo ordenado por id, paginado ({@code page} desde 0). */
    Paged<Product> listProducts(int page, int size);
}
