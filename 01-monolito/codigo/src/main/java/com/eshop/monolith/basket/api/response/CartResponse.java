package com.eshop.monolith.basket.api.response;

import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.shared.api.response.Currencies;
import java.util.List;

/** {@code version} es la misma que viaja en el header ETag y que el cliente devuelve en If-Match. */
public record CartResponse(List<CartItemResponse> items, String total, String currency, long version) {

    public static CartResponse from(ShoppingCart cart) {
        return new CartResponse(
                cart.items().stream().map(CartItemResponse::from).toList(),
                cart.total().toPlainString(),
                Currencies.DEFAULT,
                cart.version());
    }
}
