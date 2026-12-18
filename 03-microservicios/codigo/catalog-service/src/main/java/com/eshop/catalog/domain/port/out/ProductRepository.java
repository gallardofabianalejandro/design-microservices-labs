package com.eshop.catalog.domain.port.out;

import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.model.Paged;
import java.util.Optional;

/** Puerto de salida del catalogo; la implementacion va en infrastructure/persistence. */
public interface ProductRepository {

    /** Productos ordenados por id. */
    Paged<Product> findAll(int page, int size);

    Optional<Product> findById(long id);

    /** Guarda el nuevo precio y devuelve el producto; vacio si no existe. */
    Optional<Product> updatePrice(long id, java.math.BigDecimal price);

    /** Una sola consulta para todos los ids; los inexistentes no aparecen. */
    java.util.List<Product> findByIds(java.util.Collection<Long> ids);
}
