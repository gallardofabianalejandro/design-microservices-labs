package com.eshop.monolith.catalog.application.usecase;

import com.eshop.monolith.catalog.domain.exception.ProductNotFoundException;
import com.eshop.monolith.catalog.domain.model.Product;
import com.eshop.monolith.catalog.domain.port.in.GetProductUseCase;
import com.eshop.monolith.catalog.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.catalog.domain.port.out.ProductRepository;
import com.eshop.monolith.shared.domain.model.Paged;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogUseCaseImpl implements ListProductsUseCase, GetProductUseCase {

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

    @Override
    @Transactional(readOnly = true)
    public Product getProduct(long productId) {
        return products.findById(productId).orElseThrow(() -> new ProductNotFoundException(productId));
    }
}
