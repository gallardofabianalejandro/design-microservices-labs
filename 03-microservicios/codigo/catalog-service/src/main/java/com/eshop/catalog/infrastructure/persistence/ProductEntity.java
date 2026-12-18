package com.eshop.catalog.infrastructure.persistence;

import com.eshop.catalog.domain.model.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Entidad JPA del catalogo (clase mutable con constructor sin argumentos; el dominio es un record). */
@Entity
@Table(schema = "catalog", name = "product")
public class ProductEntity {

    @Id
    private long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "image_url", nullable = false, length = 200)
    private String imageUrl;

    protected ProductEntity() {}

    void changePrice(BigDecimal newPrice) {
        this.price = newPrice;
    }

    Product toDomain() {
        return new Product(id, name, description, price, imageUrl);
    }
}
