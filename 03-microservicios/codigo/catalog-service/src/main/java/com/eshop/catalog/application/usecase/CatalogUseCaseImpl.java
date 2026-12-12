package com.eshop.catalog.application.usecase;

import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.port.in.ListProductsUseCase;
import com.eshop.catalog.domain.port.out.ProductRepository;
import com.eshop.catalog.domain.model.Paged;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogUseCaseImpl implements ListProductsUseCase {

    private final ProductRepository products;

    public CatalogUseCaseImpl(ProductRepository products) {
        this.products = products;
    }

    @Override
    @Cacheable(cacheNames = "products", key = "#page + '-' + #size")
    @Transactional(readOnly = true)
    public Paged<Product> listProducts(int page, int size) {
        return products.findAll(page, size);
    }

}
