package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.ShoppingCart;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/** Un carrito por usuario. Las lineas conservan su orden en la columna position. */
@Entity
@Table(name = "cart")
public class CartEntity {

    @Id
    @Column(name = "user_name", length = 100)
    private String userName;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cart_item", joinColumns = @JoinColumn(name = "user_name"))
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

    ShoppingCart toDomain() {
        return new ShoppingCart(
                userName, items.stream().map(CartItemEmbeddable::toDomain).toList());
    }
}
