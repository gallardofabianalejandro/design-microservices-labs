package com.eshop.basket.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.basket.application.usecase.CartUseCaseImpl;
import com.eshop.basket.domain.exception.CartItemNotFoundException;
import com.eshop.basket.domain.exception.CartVersionMismatchException;
import com.eshop.basket.domain.exception.CatalogUnavailableException;
import com.eshop.basket.domain.exception.ProductNotFoundException;
import com.eshop.basket.domain.model.CatalogProduct;
import com.eshop.basket.domain.model.ShoppingCart;
import com.eshop.basket.domain.port.out.CartRepository;
import com.eshop.basket.domain.port.out.ProductCatalog;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Unit puro: los puertos de salida se mockean, sin Spring. */
class CartUseCaseImplTest {

    private static final CatalogProduct LANTERN = new CatalogProduct(1L, "Camping Lantern", new BigDecimal("19.99"));

    private final ProductCatalog catalog = mock(ProductCatalog.class);
    private final CartRepository carts = mock(CartRepository.class);
    private final CartUseCaseImpl cartUseCase = new CartUseCaseImpl(catalog, carts);

    private static ShoppingCart cartWithLantern(long version) {
        return new ShoppingCart("swn", ShoppingCart.empty("swn").addProduct(LANTERN).items(), version);
    }

    @Test
    void getCart_whenNothingStored_thenReturnsEmptyCartVersionZeroWithoutSaving() {
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());

        var cart = cartUseCase.getCart("swn");

        assertThat(cart.isEmpty()).isTrue();
        assertThat(cart.version()).isZero();
        verify(carts, never()).save(any());
    }

    @Test
    void setQuantity_whenVersionMatches_thenSavesCartWithTheQuantity() {
        when(catalog.find(1L)).thenReturn(LANTERN);
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());
        when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var cart = cartUseCase.setQuantity("swn", 1L, 3, 0);

        assertThat(cart.items().getFirst().quantity()).isEqualTo(3);
        verify(carts).save(cart);
    }

    @Test
    void setQuantity_whenVersionIsStale_thenThrowsAndDoesNotSave() {
        when(catalog.find(1L)).thenReturn(LANTERN);
        when(carts.findByUserName("swn")).thenReturn(Optional.of(cartWithLantern(2)));

        assertThatThrownBy(() -> cartUseCase.setQuantity("swn", 1L, 3, 1))
                .isInstanceOf(CartVersionMismatchException.class);
        verify(carts, never()).save(any());
    }

    @Test
    void setQuantity_whenProductDoesNotExist_thenThrowsAndDoesNotSave() {
        when(catalog.find(9L)).thenThrow(new ProductNotFoundException(9L));

        assertThatThrownBy(() -> cartUseCase.setQuantity("swn", 9L, 1, 0)).isInstanceOf(ProductNotFoundException.class);
        verify(carts, never()).save(any());
    }

    @Test
    void setQuantity_whenCatalogIsUnavailable_thenThrowsAndDoesNotSave() {
        when(catalog.find(1L)).thenThrow(new CatalogUnavailableException("sin catalogo"));

        assertThatThrownBy(() -> cartUseCase.setQuantity("swn", 1L, 1, 0)).isInstanceOf(CatalogUnavailableException.class);
        verify(carts, never()).save(any());
    }

    @Test
    void removeFromCart_whenItemInCart_thenSavesCartWithoutIt() {
        when(carts.findByUserName("swn")).thenReturn(Optional.of(cartWithLantern(1)));
        when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(cartUseCase.removeFromCart("swn", 1L, 1).isEmpty()).isTrue();
    }

    @Test
    void removeFromCart_whenItemMissing_thenThrows() {
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartUseCase.removeFromCart("swn", 1L, 0))
                .isInstanceOf(CartItemNotFoundException.class);
    }

    @Test
    void removeFromCart_whenVersionIsStale_thenThrows() {
        when(carts.findByUserName("swn")).thenReturn(Optional.of(cartWithLantern(3)));

        assertThatThrownBy(() -> cartUseCase.removeFromCart("swn", 1L, 2))
                .isInstanceOf(CartVersionMismatchException.class);
    }


    @Test
    void clearCart_whenVersionMatches_thenDeletesTheCart() {
        when(carts.findByUserName("swn")).thenReturn(Optional.of(cartWithLantern(2)));

        cartUseCase.clearCart("swn", 2);

        verify(carts).deleteByUserName("swn");
    }

    @Test
    void clearCart_whenSomeoneChangedTheCartAfterTheRead_thenThrowsAndKeepsIt() {
        when(carts.findByUserName("swn")).thenReturn(Optional.of(cartWithLantern(3)));

        assertThatThrownBy(() -> cartUseCase.clearCart("swn", 2)).isInstanceOf(CartVersionMismatchException.class);
        verify(carts, never()).deleteByUserName(anyString());
    }

    @Test
    void clearCart_whenThereIsNoCartAndVersionIsZero_thenDoesNothingWithoutFailing() {
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());

        cartUseCase.clearCart("swn", 0);

        verify(carts).deleteByUserName("swn");
    }
}
