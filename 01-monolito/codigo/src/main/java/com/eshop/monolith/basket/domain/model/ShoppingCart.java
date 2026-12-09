package com.eshop.monolith.basket.domain.model;

import com.eshop.monolith.basket.domain.exception.CartItemNotFoundException;
import com.eshop.monolith.catalog.domain.model.Product;
import com.eshop.monolith.shared.domain.model.Text;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Carrito de un usuario (uno por usuario). Inmutable: cada operacion devuelve un carrito nuevo. {@code version} es la
 * version de la fila para el bloqueo optimista: 0 mientras el carrito no existe en el almacen.
 */
public record ShoppingCart(String userName, List<CartItem> items, long version) {

    private static final String DEFAULT_COLOR = "Blue";

    public ShoppingCart {
        userName = Text.required(userName, "userName", 100);
        items = List.copyOf(items);
        if (version < 0) {
            throw new IllegalArgumentException("version no puede ser negativa");
        }
    }

    public ShoppingCart(String userName, List<CartItem> items) {
        this(userName, items, 0);
    }

    public static ShoppingCart empty(String userName) {
        return new ShoppingCart(userName, List.of(), 0);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public BigDecimal total() {
        return items.stream().map(CartItem::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Si el producto ya esta en el carrito suma una unidad; si no, agrega una linea nueva. */
    public ShoppingCart addProduct(Product product) {
        var updated = new ArrayList<>(items);
        var index = indexOf(product.id());
        if (index >= 0) {
            var existing = updated.get(index);
            updated.set(index, existing.withQuantity(existing.quantity() + 1));
        } else {
            updated.add(new CartItem(product.id(), product.name(), product.price(), DEFAULT_COLOR, 1));
        }
        return new ShoppingCart(userName, updated, version);
    }

    /** Cantidad absoluta: agrega la linea si el producto no estaba, o reemplaza su cantidad (repetirlo da lo mismo). */
    public ShoppingCart setQuantity(Product product, int quantity) {
        var updated = new ArrayList<>(items);
        var index = indexOf(product.id());
        if (index >= 0) {
            updated.set(index, items.get(index).withQuantity(quantity));
        } else {
            updated.add(new CartItem(product.id(), product.name(), product.price(), DEFAULT_COLOR, quantity));
        }
        return new ShoppingCart(userName, updated, version);
    }

    public ShoppingCart removeProduct(long productId) {
        var index = requireIndex(productId);
        var updated = new ArrayList<>(items);
        updated.remove(index);
        return new ShoppingCart(userName, updated, version);
    }

    public ShoppingCart changeQuantity(long productId, int quantity) {
        var index = requireIndex(productId);
        var updated = new ArrayList<>(items);
        updated.set(index, items.get(index).withQuantity(quantity));
        return new ShoppingCart(userName, updated, version);
    }

    private int requireIndex(long productId) {
        var index = indexOf(productId);
        if (index < 0) {
            throw new CartItemNotFoundException(productId);
        }
        return index;
    }

    private int indexOf(long productId) {
        for (var i = 0; i < items.size(); i++) {
            if (items.get(i).productId() == productId) {
                return i;
            }
        }
        return -1;
    }
}
