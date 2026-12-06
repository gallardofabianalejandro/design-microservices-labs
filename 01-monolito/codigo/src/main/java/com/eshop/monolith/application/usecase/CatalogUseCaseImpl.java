package com.eshop.monolith.application.usecase;

import com.eshop.monolith.domain.model.Product;
import com.eshop.monolith.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.domain.port.out.ProductRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CatalogUseCaseImpl implements ListProductsUseCase {

    private final ProductRepository products;

    public CatalogUseCaseImpl(ProductRepository products) {
        this.products = products;
    }

    @Override
    public List<Product> listProducts() {
        return products.findAll();
    }
}
