package com.eshop.monolith.basket.api.rest;

import com.eshop.monolith.basket.api.request.SetQuantityRequest;
import com.eshop.monolith.basket.api.response.CartResponse;
import com.eshop.monolith.basket.domain.port.in.GetCartUseCase;
import com.eshop.monolith.basket.domain.port.in.RemoveFromCartUseCase;
import com.eshop.monolith.basket.domain.port.in.SetCartItemQuantityUseCase;
import com.eshop.monolith.shared.api.rest.ApiV1;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Carrito del usuario autenticado (el usuario sale siempre del token). Cada respuesta lleva el ETag con la version; las
 * mutaciones exigen ese valor en If-Match.
 */
@ApiV1
@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    private final GetCartUseCase getCart;
    private final SetCartItemQuantityUseCase setQuantity;
    private final RemoveFromCartUseCase removeFromCart;

    public CartController(
            GetCartUseCase getCart, SetCartItemQuantityUseCase setQuantity, RemoveFromCartUseCase removeFromCart) {
        this.getCart = getCart;
        this.setQuantity = setQuantity;
        this.removeFromCart = removeFromCart;
    }

    @GetMapping
    public ResponseEntity<CartResponse> get(Authentication authentication) {
        return respond(CartResponse.from(getCart.getCart(authentication.getName())));
    }

    @PutMapping("/items/{productId}")
    public ResponseEntity<CartResponse> setQuantity(
            Authentication authentication,
            @PathVariable long productId,
            @RequestHeader(name = "If-Match", required = false) String ifMatch,
            @Valid @RequestBody SetQuantityRequest request) {
        var cart = setQuantity.setQuantity(
                authentication.getName(), productId, request.quantity(), requiredVersion(ifMatch));
        return respond(CartResponse.from(cart));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<CartResponse> remove(
            Authentication authentication,
            @PathVariable long productId,
            @RequestHeader(name = "If-Match", required = false) String ifMatch) {
        var cart = removeFromCart.removeFromCart(authentication.getName(), productId, requiredVersion(ifMatch));
        return respond(CartResponse.from(cart));
    }

    private static long requiredVersion(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new PreconditionRequiredException();
        }
        return ETags.parseVersion(ifMatch);
    }

    private static ResponseEntity<CartResponse> respond(CartResponse cart) {
        return ResponseEntity.ok().eTag(ETags.of(cart.version())).body(cart);
    }
}
