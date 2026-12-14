package com.eshop.bff.domain.port.in;

import com.eshop.bff.domain.model.Paged;
import com.eshop.bff.domain.model.Product;
import com.eshop.bff.domain.model.ProductResult;
import com.eshop.bff.domain.model.UserCredentials;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface CatalogQueries {

    Paged<Product> products(int page, int size, UserCredentials credentials);

    /** @param id texto del ID GraphQL; debe ser numerico */
    Optional<Product> product(String id, UserCredentials credentials);

    /** Resuelve cada id una sola vez, en paralelo y con concurrencia acotada; nunca lanza por un id puntual. */
    Map<Long, ProductResult> productsByIds(Collection<Long> ids, UserCredentials credentials);
}
