package com.eshop.monolith.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.monolith.application.usecase.CartUseCaseImpl;
import com.eshop.monolith.application.usecase.CatalogUseCaseImpl;
import com.eshop.monolith.application.usecase.CheckoutUseCaseImpl;
import com.eshop.monolith.domain.exception.CartItemNotFoundException;
import com.eshop.monolith.domain.exception.EmptyCartException;
import com.eshop.monolith.domain.exception.ProductNotFoundException;
import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.model.Product;
import com.eshop.monolith.domain.model.ShippingAddress;
import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.domain.port.out.CartRepository;
import com.eshop.monolith.domain.port.out.OrderRepository;
import com.eshop.monolith.domain.port.out.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Unit puro: los puertos de salida se mockean, sin Spring. */
class UseCasesTest {

    private static final Product LANTERN = new Product(1L, "Camping Lantern", "desc", new BigDecimal("19.99"), "p8.png");
    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");

    private final ProductRepository products = mock(ProductRepository.class);
    private final CartRepository carts = mock(CartRepository.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final CartUseCaseImpl cartUseCase = new CartUseCaseImpl(products, carts);
    private final CheckoutUseCaseImpl checkoutUseCase = new CheckoutUseCaseImpl(carts, orders);

    @Test
    void listProducts_whenCalled_thenDelegatesToRepository() {
        when(products.findAll()).thenReturn(List.of(LANTERN));

        assertThat(new CatalogUseCaseImpl(products).listProducts()).containsExactly(LANTERN);
    }

    @Test
    void getCart_whenNothingStored_thenReturnsEmptyCartWithoutSavingIt() {
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());

        var cart = cartUseCase.getCart("swn");

        assertThat(cart.isEmpty()).isTrue();
        verify(carts, never()).save(any());
    }

    @Test
    void addToCart_whenProductExists_thenSavesCartWithTheItem() {
        when(products.findById(1L)).thenReturn(Optional.of(LANTERN));
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());
        when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var cart = cartUseCase.addToCart("swn", 1L);

        assertThat(cart.items()).hasSize(1);
        verify(carts).save(cart);
    }

    @Test
    void addToCart_whenProductDoesNotExist_thenThrowsAndDoesNotSave() {
        when(products.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartUseCase.addToCart("swn", 9L)).isInstanceOf(ProductNotFoundException.class);
        verify(carts, never()).save(any());
    }

    @Test
    void removeFromCart_whenItemInCart_thenSavesCartWithoutIt() {
        when(carts.findByUserName("swn")).thenReturn(Optional.of(ShoppingCart.empty("swn").addProduct(LANTERN)));
        when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(cartUseCase.removeFromCart("swn", 1L).isEmpty()).isTrue();
    }

    @Test
    void removeFromCart_whenItemMissing_thenThrows() {
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartUseCase.removeFromCart("swn", 1L)).isInstanceOf(CartItemNotFoundException.class);
    }

    @Test
    void changeQuantity_whenItemInCart_thenSavesNewQuantity() {
        when(carts.findByUserName("swn")).thenReturn(Optional.of(ShoppingCart.empty("swn").addProduct(LANTERN)));
        when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(cartUseCase.changeQuantity("swn", 1L, 4).items().getFirst().quantity()).isEqualTo(4);
    }

    @Test
    void checkout_whenCartHasItems_thenSavesOrderAndDeletesCart() {
        when(carts.findByUserName("swn")).thenReturn(Optional.of(ShoppingCart.empty("swn").addProduct(LANTERN)));
        when(orders.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var order = checkoutUseCase.checkout("swn", ADDRESS);

        assertThat(order.totalPrice()).isEqualByComparingTo("19.99");
        verify(orders).save(order);
        verify(carts).deleteByUserName("swn");
    }

    @Test
    void checkout_whenNoCart_thenThrowsAndKeepsEverythingUntouched() {
        when(carts.findByUserName("swn")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", ADDRESS)).isInstanceOf(EmptyCartException.class);
        verify(orders, never()).save(any());
        verify(carts, never()).deleteByUserName(any());
    }

    @Test
    void listOrders_whenCalled_thenReturnsTheUserOrders() {
        var order = Order.place(ShoppingCart.empty("swn").addProduct(LANTERN), ADDRESS);
        when(orders.findByUserName("swn")).thenReturn(List.of(order));

        assertThat(checkoutUseCase.listOrders("swn")).containsExactly(order);
    }
}
