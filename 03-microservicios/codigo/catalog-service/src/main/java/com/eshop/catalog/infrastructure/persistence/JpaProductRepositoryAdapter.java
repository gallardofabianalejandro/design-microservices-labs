package com.eshop.catalog.infrastructure.persistence;

import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.port.out.ProductRepository;
import com.eshop.catalog.domain.model.Paged;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Catalogo en PostgreSQL (db/migration/V1 y V2). */
@Repository
public class JpaProductRepositoryAdapter implements ProductRepository {

    private final ProductJpaRepository jpa;

    public JpaProductRepositoryAdapter(ProductJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional(readOnly = true)
    public Paged<Product> findAll(int page, int size) {
        var result = jpa.findAll(PageRequest.of(page, size, Sort.by("id")));
        return new Paged<>(
                result.getContent().stream().map(ProductEntity::toDomain).toList(),
                page,
                size,
                result.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<Product> findByIds(java.util.Collection<Long> ids) {
        return ids.isEmpty() ? java.util.List.of() : jpa.findAllById(ids).stream().map(ProductEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public Optional<Product> updatePrice(long id, java.math.BigDecimal price) {
        return jpa.findById(id).map(entity -> {
            entity.changePrice(price);
            return entity.toDomain();
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findById(long id) {
        return jpa.findById(id).map(ProductEntity::toDomain);
    }
}
