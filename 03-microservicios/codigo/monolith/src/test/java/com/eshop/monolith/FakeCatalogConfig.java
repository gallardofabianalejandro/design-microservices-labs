package com.eshop.monolith;

import com.eshop.monolith.basket.domain.exception.ProductNotFoundException;
import com.eshop.monolith.basket.domain.model.CatalogProduct;
import com.eshop.monolith.basket.domain.port.out.ProductCatalog;
import java.math.BigDecimal;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Catalogo en memoria para las pruebas que no son del cliente HTTP: productos 1 a 9, el resto no existe. */
@TestConfiguration
public class FakeCatalogConfig {

    @Bean
    @Primary
    ProductCatalog fakeCatalog() {
        return id -> {
            if (id < 1 || id > 9) {
                throw new ProductNotFoundException(id);
            }
            return new CatalogProduct(id, "Producto " + id, new BigDecimal("19.99"));
        };
    }
}
