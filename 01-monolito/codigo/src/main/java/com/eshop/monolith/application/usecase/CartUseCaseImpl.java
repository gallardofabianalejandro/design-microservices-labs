package com.eshop.monolith.application.usecase;

import com.eshop.monolith.domain.exception.ProductNotFoundException;
import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.domain.port.in.AddToCartUseCase;
import com.eshop.monolith.domain.port.in.ChangeItemQuantityUseCase;
import com.eshop.monolith.domain.port.in.GetCartUseCase;
import com.eshop.monolith.domain.port.in.RemoveFromCartUseCase;
import com.eshop.monolith.domain.port.out.CartRepository;
import com.eshop.monolith.domain.port.out.ProductRepository;
import org.springframework.stereotype.Service;

/** Casos de uso del carrito. Las reglas viven en ShoppingCart; aca solo se orquesta y se guarda. */
@Service
public class CartUseCaseImpl
        implements GetCartUseCase, AddToCartUseCase, RemoveFromCartUseCase, ChangeItemQuantityUseCase {

    private final ProductRepository products;
    private final CartRepository carts;

    public CartUseCaseImpl(ProductRepository products, CartRepository carts) {
        this.products = products;
        this.carts = carts;
    }

    @Override
    public ShoppingCart getCart(String userName) {
        return carts.findByUserName(userName).orElseGet(() -> ShoppingCart.empty(userName));
    }

    @Override
    public ShoppingCart addToCart(String userName, long productId) {
        var product = products.findById(productId).orElseThrow(() -> new ProductNotFoundException(productId));
        return carts.save(getCart(userName).addProduct(product));
    }

    @Override
    public ShoppingCart removeFromCart(String userName, long productId) {
        return carts.save(getCart(userName).removeProduct(productId));
    }

    @Override
    public ShoppingCart changeQuantity(String userName, long productId, int quantity) {
        return carts.save(getCart(userName).changeQuantity(productId, quantity));
    }
}
