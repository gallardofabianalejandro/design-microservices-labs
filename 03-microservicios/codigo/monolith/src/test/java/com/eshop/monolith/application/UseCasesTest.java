package com.eshop.monolith.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.monolith.basket.application.usecase.CartUseCaseImpl;
import com.eshop.monolith.basket.domain.exception.CartItemNotFoundException;
import com.eshop.monolith.basket.domain.exception.CartVersionMismatchException;
import com.eshop.monolith.basket.domain.model.ShoppingCart;
import com.eshop.monolith.basket.domain.port.out.CartRepository;
import com.eshop.monolith.basket.domain.exception.CatalogUnavailableException;
import com.eshop.monolith.basket.domain.exception.ProductNotFoundException;
import com.eshop.monolith.basket.domain.model.CatalogProduct;
import com.eshop.monolith.basket.domain.port.out.ProductCatalog;
import com.eshop.monolith.ordering.application.usecase.CheckoutUseCaseImpl;
import com.eshop.monolith.ordering.domain.exception.EmptyCartException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyInProgressException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyReusedException;
import com.eshop.monolith.ordering.domain.exception.OrderNotFoundException;
import com.eshop.monolith.ordering.domain.model.IdempotentOrder;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import com.eshop.monolith.ordering.domain.port.out.IdempotencyGuard;
import com.eshop.monolith.ordering.domain.port.out.OrderRepository;
import com.eshop.monolith.shared.domain.model.Paged;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit puro: los puertos de salida se mockean, sin Spring. */
class UseCasesTest {

    private static final CatalogProduct LANTERN = new CatalogProduct(1L, "Camping Lantern", new BigDecimal("19.99"));
    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");
    private static final ShippingAddress OTHER = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 2");
    private static final String KEY = "6f1c2c1e-0a54-4a5e-9f3a-0d5d6f8f9a11";

    private final ProductCatalog catalog = mock(ProductCatalog.class);
    private final CartRepository carts = mock(CartRepository.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final IdempotencyGuard guard = mock(IdempotencyGuard.class);
    private final CartUseCaseImpl cartUseCase = new CartUseCaseImpl(catalog, carts);
    private final CheckoutUseCaseImpl checkoutUseCase = new CheckoutUseCaseImpl(cartUseCase, cartUseCase, orders, guard);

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
    void checkout_whenFirstTimeWithItems_thenSavesOrderDeletesCartAndCompletesKey() {
        when(guard.tryAcquire(anyString())).thenReturn(true);
        when(carts.findByUserName("swn")).thenReturn(Optional.of(cartWithLantern(1)));
        when(orders.save(any(), anyString(), anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = checkoutUseCase.checkout("swn", ADDRESS, KEY);

        assertThat(result.replayed()).isFalse();
        assertThat(result.order().totalPrice()).isEqualByComparingTo("19.99");
        verify(carts).deleteByUserName("swn");
        verify(guard).complete("swn:checkout:" + KEY);
    }

    @Test
    void checkout_whenNoCart_thenThrowsAndKeepsEverythingUntouched() {
        when(guard.tryAcquire(anyString())).thenReturn(true);
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", ADDRESS, KEY)).isInstanceOf(EmptyCartException.class);
        verify(orders, never()).save(any(), anyString(), anyString());
        verify(carts, never()).deleteByUserName(any());
    }

    @Test
    void checkout_whenKeyAlreadyUsedWithSameAddress_thenReplaysTheExistingOrder() {
        var existing = Order.place(cartWithLantern(1), ADDRESS);
        var captured = new String[1];
        when(guard.tryAcquire(anyString())).thenReturn(true).thenReturn(false);
        when(carts.findByUserName("swn")).thenReturn(Optional.of(cartWithLantern(1)));
        when(orders.save(any(), anyString(), anyString())).thenAnswer(invocation -> {
            captured[0] = invocation.getArgument(2);
            return existing;
        });
        checkoutUseCase.checkout("swn", ADDRESS, KEY);
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.of(new IdempotentOrder(existing, captured[0])));

        var replay = checkoutUseCase.checkout("swn", ADDRESS, KEY);

        assertThat(replay.replayed()).isTrue();
        assertThat(replay.order()).isEqualTo(existing);
    }

    @Test
    void checkout_whenKeyReusedWithDifferentAddress_thenThrows() {
        var existing = Order.place(cartWithLantern(1), ADDRESS);
        when(guard.tryAcquire(anyString())).thenReturn(false);
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.of(new IdempotentOrder(existing, "otra-huella")));

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", OTHER, KEY))
                .isInstanceOf(IdempotencyKeyReusedException.class);
    }

    @Test
    void checkout_whenKeyTakenButNoOrderYet_thenReportsInProgress() {
        when(guard.tryAcquire(anyString())).thenReturn(false);
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", ADDRESS, KEY))
                .isInstanceOf(IdempotencyKeyInProgressException.class);
    }

    @Test
    void listOrders_whenCalled_thenReturnsTheUserPage() {
        var page = new Paged<>(List.of(Order.place(cartWithLantern(1), ADDRESS)), 0, 20, 1);
        when(orders.findByUserName("swn", 0, 20)).thenReturn(page);

        assertThat(checkoutUseCase.listOrders("swn", 0, 20)).isEqualTo(page);
    }

    @Test
    void getOrder_whenNotTheUsers_thenThrowsNotFound() {
        var id = UUID.randomUUID();
        when(orders.findByIdAndUserName(id, "swn")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkoutUseCase.getOrder("swn", id)).isInstanceOf(OrderNotFoundException.class);
    }
}
