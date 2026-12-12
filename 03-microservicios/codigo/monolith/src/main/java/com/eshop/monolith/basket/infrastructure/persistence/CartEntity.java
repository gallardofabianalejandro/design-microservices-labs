package com.eshop.monolith.basket.infrastructure.persistence;

import com.eshop.monolith.basket.domain.model.ShoppingCart;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Un carrito por usuario. Las lineas conservan su orden en position; {@code version} es el bloqueo optimista. */
@Entity
@Table(schema = "basket", name = "cart")
public class CartEntity {

    @Id
    @Column(name = "user_name", length = 100)
    private String userName;

    @Version
    @Nullable
    private Long version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "basket", name = "cart_item", joinColumns = @JoinColumn(name = "user_name"))
    @OrderColumn(name = "position")
    private List<CartItemEmbeddable> items = new ArrayList<>();

    protected CartEntity() {}

    static CartEntity from(ShoppingCart cart) {
        var entity = new CartEntity();
        entity.userName = cart.userName();
        entity.apply(cart);
        return entity;
    }

    void apply(ShoppingCart cart) {
        items.clear();
        cart.items().stream().map(CartItemEmbeddable::from).forEach(items::add);
    }

    /** Version que ve el dominio: 0 es "no existe", la primera fila guardada es 1. */
    long domainVersion() {
        return version == null ? 1 : version + 1;
    }

    ShoppingCart toDomain() {
        return new ShoppingCart(
                userName, items.stream().map(CartItemEmbeddable::toDomain).toList(), domainVersion());
    }
}
