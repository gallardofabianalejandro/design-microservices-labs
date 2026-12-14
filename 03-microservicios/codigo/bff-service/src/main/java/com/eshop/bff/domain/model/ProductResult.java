package com.eshop.bff.domain.model;

/** Resultado de resolver un producto del carrito: cada caso se informa distinto al cliente. */
public sealed interface ProductResult {

    /** El producto existe. */
    record Found(Product product) implements ProductResult { }

    /** Catalogo responde pero el producto ya no existe: el campo queda null sin error. */
    record Missing() implements ProductResult { }

    /** Catalogo no respondio: el campo queda null y se informa un error. */
    record Unavailable() implements ProductResult { }
}
