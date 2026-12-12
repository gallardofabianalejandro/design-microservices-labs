package com.eshop.catalog.domain.port.in;

import com.eshop.catalog.domain.model.Product;

/** Busca un producto del catalogo por id; lo consumen otros servicios (el carrito) por HTTP. */
public interface GetProductUseCase {

    Product getProduct(long productId);
}
