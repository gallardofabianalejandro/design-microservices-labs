package com.eshop.monolith.domain.port.out;

import com.eshop.monolith.domain.model.Product;
import java.util.List;
import java.util.Optional;

/** Puerto de salida del catalogo; la implementacion va en infrastructure/persistence. */
public interface ProductRepository {

    /** Todos los productos ordenados por id. */
    List<Product> findAll();

    Optional<Product> findById(long id);
}
