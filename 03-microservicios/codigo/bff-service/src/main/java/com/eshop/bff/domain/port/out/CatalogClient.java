package com.eshop.bff.domain.port.out;

import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Paged;
import com.eshop.bff.domain.model.Product;
import com.eshop.bff.domain.model.UserCredentials;
import java.util.Optional;

public interface CatalogClient {

    /** @throws UpstreamUnavailableException si catalog no responde */
    Paged<Product> list(int page, int size, UserCredentials credentials);

    /** Vacio si el producto no existe. @throws UpstreamUnavailableException si catalog no responde */
    Optional<Product> find(long id, UserCredentials credentials);
}
