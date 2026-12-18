package com.eshop.catalog.application.usecase;

import com.eshop.catalog.domain.exception.ProductNotFoundException;
import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.port.in.GetProductUseCase;
import com.eshop.catalog.domain.port.in.GetProductsByIdsUseCase;
import com.eshop.catalog.domain.port.in.ListProductsUseCase;
import com.eshop.catalog.domain.port.out.ProductRepository;
import com.eshop.catalog.domain.model.Paged;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogUseCaseImpl implements ListProductsUseCase, GetProductUseCase, GetProductsByIdsUseCase,
                com.eshop.catalog.domain.port.in.ChangeProductPriceUseCase {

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
    public java.util.List<Product> getProducts(java.util.Collection<Long> ids) {
        var distinct = new java.util.ArrayList<>(new java.util.LinkedHashSet<>(ids));
        if (distinct.size() > MAX_IDS) {
            throw new IllegalArgumentException("Se aceptan hasta " + MAX_IDS + " ids por consulta");
        }
        return products.findByIds(distinct);
    }

    @Override
    @Caching(evict = {
        @CacheEvict(cacheNames = "product", key = "#productId"),
        @CacheEvict(cacheNames = "products", allEntries = true)
    })
    @Transactional
    public Product changePrice(long productId, java.math.BigDecimal newPrice) {
        return products.updatePrice(productId, newPrice).orElseThrow(() -> new ProductNotFoundException(productId));
    }

    @Override
    @Cacheable(cacheNames = "product", key = "#productId")
    @Transactional(readOnly = true)
    public Product getProduct(long productId) {
        return products.findById(productId).orElseThrow(() -> new ProductNotFoundException(productId));
    }
}
