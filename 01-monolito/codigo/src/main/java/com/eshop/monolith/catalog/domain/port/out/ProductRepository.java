package com.eshop.monolith.catalog.domain.port.out;

import com.eshop.monolith.catalog.domain.model.Product;
import com.eshop.monolith.shared.domain.model.Paged;
import java.util.Optional;

/** Puerto de salida del catalogo; la implementacion va en infrastructure/persistence. */
public interface ProductRepository {

    /** Productos ordenados por id. */
    Paged<Product> findAll(int page, int size);

    Optional<Product> findById(long id);
}
