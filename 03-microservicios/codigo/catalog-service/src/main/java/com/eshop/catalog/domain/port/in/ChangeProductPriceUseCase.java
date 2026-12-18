package com.eshop.catalog.domain.port.in;

import com.eshop.catalog.domain.model.Product;
import java.math.BigDecimal;

/** Cambia el precio de un producto; lanza ProductNotFoundException si no existe. */
public interface ChangeProductPriceUseCase {

    Product changePrice(long productId, BigDecimal newPrice);
}
