package com.eshop.monolith.application.usecase;

import com.eshop.monolith.domain.exception.CartVersionMismatchException;
import com.eshop.monolith.domain.exception.ProductNotFoundException;
import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.domain.port.in.GetCartUseCase;
import com.eshop.monolith.domain.port.in.RemoveFromCartUseCase;
import com.eshop.monolith.domain.port.in.SetCartItemQuantityUseCase;
import com.eshop.monolith.domain.port.out.CartRepository;
import com.eshop.monolith.domain.port.out.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso del carrito. Las reglas viven en ShoppingCart; aca se orquesta, se compara la version que leyo el cliente
 * con la vigente (If-Match) y se guarda. La lectura y el guardado van en una transaccion: si otro proceso lo toco en el
 * medio, el almacen lo detecta con el bloqueo optimista.
 */
@Service
public class CartUseCaseImpl implements GetCartUseCase, SetCartItemQuantityUseCase, RemoveFromCartUseCase {

    private final ProductRepository products;
    private final CartRepository carts;

    public CartUseCaseImpl(ProductRepository products, CartRepository carts) {
        this.products = products;
        this.carts = carts;
    }

    @Override
    @Transactional(readOnly = true)
    public ShoppingCart getCart(String userName) {
        return carts.findByUserName(userName).orElseGet(() -> ShoppingCart.empty(userName));
    }

    @Override
    @Transactional
    public ShoppingCart setQuantity(String userName, long productId, int quantity, long expectedVersion) {
        var product = products.findById(productId).orElseThrow(() -> new ProductNotFoundException(productId));
        var cart = currentCart(userName, expectedVersion);
        return carts.save(cart.setQuantity(product, quantity));
    }

    @Override
    @Transactional
    public ShoppingCart removeFromCart(String userName, long productId, long expectedVersion) {
        var cart = currentCart(userName, expectedVersion);
        return carts.save(cart.removeProduct(productId));
    }

    private ShoppingCart currentCart(String userName, long expectedVersion) {
        var cart = carts.findByUserName(userName).orElseGet(() -> ShoppingCart.empty(userName));
        if (cart.version() != expectedVersion) {
            throw new CartVersionMismatchException(expectedVersion, cart.version());
        }
        return cart;
    }
}
