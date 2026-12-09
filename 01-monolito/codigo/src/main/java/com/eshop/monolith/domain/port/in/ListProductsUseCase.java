package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.Paged;
import com.eshop.monolith.domain.model.Product;

public interface ListProductsUseCase {

    /** Catalogo ordenado por id, paginado ({@code page} desde 0). */
    Paged<Product> listProducts(int page, int size);
}
