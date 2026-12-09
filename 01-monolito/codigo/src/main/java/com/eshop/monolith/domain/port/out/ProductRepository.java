package com.eshop.monolith.domain.port.out;

import com.eshop.monolith.domain.model.Paged;
import com.eshop.monolith.domain.model.Product;
import java.util.Optional;

/** Puerto de salida del catalogo; la implementacion va en infrastructure/persistence. */
public interface ProductRepository {

    /** Productos ordenados por id. */
    Paged<Product> findAll(int page, int size);

    Optional<Product> findById(long id);
}
