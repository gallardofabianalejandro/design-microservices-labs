package com.eshop.basket.domain.port.out;

import com.eshop.basket.domain.model.CatalogProduct;

/** Consulta de productos al catalogo, que vive en otro servicio. */
public interface ProductCatalog {

    /** @throws com.eshop.basket.domain.exception.ProductNotFoundException si no existe
     *  @throws com.eshop.basket.domain.exception.CatalogUnavailableException si el catalogo no responde */
    CatalogProduct find(long productId);
}
