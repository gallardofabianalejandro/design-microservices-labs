package com.eshop.monolith.catalog.domain.port.in;

import com.eshop.monolith.catalog.domain.model.Product;

/** Busca un producto del catalogo; lo usan otros modulos (el carrito) en vez de leer la tabla. */
public interface GetProductUseCase {

    Product getProduct(long productId);
}
