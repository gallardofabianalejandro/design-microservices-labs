package com.eshop.monolith.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.monolith.ordering.application.usecase.CheckoutUseCaseImpl;
import com.eshop.monolith.ordering.domain.exception.CartChangedException;
import com.eshop.monolith.ordering.domain.exception.CartUnavailableException;
import com.eshop.monolith.ordering.domain.exception.EmptyCartException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyInProgressException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyReusedException;
import com.eshop.monolith.ordering.domain.exception.OrderNotFoundException;
import com.eshop.monolith.ordering.domain.model.CartSnapshot;
import com.eshop.monolith.ordering.domain.model.IdempotentOrder;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.model.OrderLine;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import com.eshop.monolith.ordering.domain.port.out.CartClient;
import com.eshop.monolith.ordering.domain.port.out.IdempotencyGuard;
import com.eshop.monolith.ordering.domain.port.out.OrderRepository;
import com.eshop.monolith.shared.domain.model.Paged;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

/** Unit puro: los puertos de salida se mockean, sin Spring. */
class UseCasesTest {

    private static final OrderLine LANTERN = new OrderLine(1L, "Camping Lantern", new BigDecimal("19.99"), "Blue", 1);
    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");
    private static final ShippingAddress OTHER = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 2");
    private static final String KEY = "6f1c2c1e-0a54-4a5e-9f3a-0d5d6f8f9a11";
    private static final String SCOPED = "swn:checkout:" + KEY;

    private final CartClient carts = mock(CartClient.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final IdempotencyGuard guard = mock(IdempotencyGuard.class);
    private final CheckoutUseCaseImpl checkoutUseCase =
            new CheckoutUseCaseImpl(carts, orders, guard, TransactionOperations.withoutTransaction());

    private static CartSnapshot cartWithLantern(long version) {
        return new CartSnapshot(List.of(LANTERN), version);
    }

    @Test
    void checkout_whenFirstTimeWithItems_thenSavesOrderCompletesKeyAndClearsTheCartAtTheReadVersion() {
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());
        when(carts.current()).thenReturn(cartWithLantern(4));
        when(guard.tryAcquire(SCOPED)).thenReturn(true);
        when(orders.save(any(), anyString(), anyString())).thenAnswer(i -> i.getArgument(0));

        var result = checkoutUseCase.checkout("swn", ADDRESS, KEY);

        assertThat(result.replayed()).isFalse();
        assertThat(result.order().items()).containsExactly(LANTERN);
        verify(guard).complete(SCOPED);
        verify(carts).clear(4);
    }

    @Test
    void checkout_whenCartIsEmpty_thenThrowsAndTakesNoKey() {
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());
        when(carts.current()).thenReturn(new CartSnapshot(List.of(), 0));
        when(guard.tryAcquire(SCOPED)).thenReturn(true);

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", ADDRESS, KEY)).isInstanceOf(EmptyCartException.class);
        verify(orders, never()).save(any(), anyString(), anyString());
        verify(carts, never()).clear(anyLong());
    }

    @Test
    void checkout_whenCartServiceIsDown_thenFailsBeforeTakingTheKey() {
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());
        when(carts.current()).thenThrow(new CartUnavailableException("caido"));

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", ADDRESS, KEY)).isInstanceOf(CartUnavailableException.class);
        verify(guard, never()).tryAcquire(anyString());
        verify(orders, never()).save(any(), anyString(), anyString());
    }

    @Test
    void checkout_whenClearingFailsAfterTheOrderIsSaved_thenTheOrderIsStillReturned() {
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());
        when(carts.current()).thenReturn(cartWithLantern(4));
        when(guard.tryAcquire(SCOPED)).thenReturn(true);
        when(orders.save(any(), anyString(), anyString())).thenAnswer(i -> i.getArgument(0));
        doThrow(new CartUnavailableException("caido")).when(carts).clear(4);

        var result = checkoutUseCase.checkout("swn", ADDRESS, KEY);

        assertThat(result.replayed()).isFalse();
        verify(guard).complete(SCOPED);
    }

    @Test
    void checkout_whenTheCartChangedBeforeClearing_thenTheOrderIsStillReturned() {
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());
        when(carts.current()).thenReturn(cartWithLantern(4));
        when(guard.tryAcquire(SCOPED)).thenReturn(true);
        when(orders.save(any(), anyString(), anyString())).thenAnswer(i -> i.getArgument(0));
        doThrow(new CartChangedException("cambio")).when(carts).clear(4);

        assertThat(checkoutUseCase.checkout("swn", ADDRESS, KEY).replayed()).isFalse();
    }

    private static IdempotentOrder storedOrder(ShippingAddress address) {
        var order = Order.place("swn", cartWithLantern(4), address);
        return new IdempotentOrder(order, fingerprintOf(address));
    }

    /** Misma huella que usa el caso de uso: se obtiene guardando un pedido por el camino normal. */
    private static String fingerprintOf(ShippingAddress address) {
        var gate = mock(IdempotencyGuard.class);
        var repo = mock(OrderRepository.class);
        var carts2 = mock(CartClient.class);
        var captured = new String[1];
        when(repo.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());
        when(carts2.current()).thenReturn(cartWithLantern(4));
        when(gate.tryAcquire(SCOPED)).thenReturn(true);
        when(repo.save(any(), anyString(), anyString())).thenAnswer(i -> {
            captured[0] = i.getArgument(2);
            return i.getArgument(0);
        });
        new CheckoutUseCaseImpl(carts2, repo, gate, TransactionOperations.withoutTransaction()).checkout("swn", address, KEY);
        return captured[0];
    }

    @Test
    void checkout_whenKeyAlreadyUsedWithSameAddress_thenReplaysTheOrderAndRetriesClearingTheSameCart() {
        var stored = storedOrder(ADDRESS);
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.of(stored));
        when(carts.current()).thenReturn(cartWithLantern(5));

        var result = checkoutUseCase.checkout("swn", ADDRESS, KEY);

        assertThat(result.replayed()).isTrue();
        assertThat(result.order()).isEqualTo(stored.order());
        verify(carts).clear(5);
        verify(guard, never()).tryAcquire(anyString());
    }

    @Test
    void checkout_whenReplayFindsADifferentCart_thenReplaysWithoutClearingIt() {
        var storedOne = storedOrder(ADDRESS);
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.of(storedOne));
        when(carts.current()).thenReturn(new CartSnapshot(List.of(new OrderLine(2L, "Hiking Poles", new BigDecimal("24.99"), "Blue", 1)), 6));

        assertThat(checkoutUseCase.checkout("swn", ADDRESS, KEY).replayed()).isTrue();
        verify(carts, never()).clear(anyLong());
    }

    @Test
    void checkout_whenReplayAndCartServiceIsDown_thenStillReturnsTheOrder() {
        var storedOne = storedOrder(ADDRESS);
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.of(storedOne));
        when(carts.current()).thenThrow(new CartUnavailableException("caido"));

        assertThat(checkoutUseCase.checkout("swn", ADDRESS, KEY).replayed()).isTrue();
    }

    @Test
    void checkout_whenKeyReusedWithDifferentAddress_thenThrows() {
        var storedOne = storedOrder(ADDRESS);
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.of(storedOne));

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", OTHER, KEY)).isInstanceOf(IdempotencyKeyReusedException.class);
    }

    @Test
    void checkout_whenKeyTakenByARaceButNoOrderYet_thenReportsInProgress() {
        when(orders.findByIdempotencyKey("swn", KEY)).thenReturn(Optional.empty());
        when(carts.current()).thenReturn(cartWithLantern(4));
        when(guard.tryAcquire(SCOPED)).thenReturn(false);

        assertThatThrownBy(() -> checkoutUseCase.checkout("swn", ADDRESS, KEY)).isInstanceOf(IdempotencyKeyInProgressException.class);
    }

    @Test
    void listOrders_whenCalled_thenReturnsTheUserPage() {
        var page = new Paged<>(List.of(Order.place("swn", cartWithLantern(1), ADDRESS)), 0, 20, 1);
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
