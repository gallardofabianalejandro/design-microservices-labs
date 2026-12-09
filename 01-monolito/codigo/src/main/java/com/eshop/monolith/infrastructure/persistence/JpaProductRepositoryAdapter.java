package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.Product;
import com.eshop.monolith.domain.port.out.ProductRepository;
import java.util.List;
import java.util.Optional;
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
    public List<Product> findAll() {
        return jpa.findAllByOrderByIdAsc().stream().map(ProductEntity::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findById(long id) {
        return jpa.findById(id).map(ProductEntity::toDomain);
    }
}
