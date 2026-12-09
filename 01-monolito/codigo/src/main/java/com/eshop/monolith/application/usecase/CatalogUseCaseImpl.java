package com.eshop.monolith.application.usecase;

import com.eshop.monolith.domain.model.Paged;
import com.eshop.monolith.domain.model.Product;
import com.eshop.monolith.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.domain.port.out.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogUseCaseImpl implements ListProductsUseCase {

    private final ProductRepository products;

    public CatalogUseCaseImpl(ProductRepository products) {
        this.products = products;
    }

    @Override
    @Transactional(readOnly = true)
    public Paged<Product> listProducts(int page, int size) {
        return products.findAll(page, size);
    }
}
