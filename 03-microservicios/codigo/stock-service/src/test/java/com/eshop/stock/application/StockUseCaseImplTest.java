package com.eshop.stock.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.stock.application.usecase.StockUseCaseImpl;
import com.eshop.stock.domain.exception.IdempotencyKeyReusedException;
import com.eshop.stock.domain.exception.OutOfStockException;
import com.eshop.stock.domain.exception.StockItemNotFoundException;
import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReservationLine;
import com.eshop.stock.domain.model.ReservationRequest;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.model.StockLevel;
import com.eshop.stock.domain.port.out.StockRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StockUseCaseImplTest {

    private final StockRepository repository = mock(StockRepository.class);
    private final StockUseCaseImpl useCase = new StockUseCaseImpl(repository);
    private final UUID orderId = UUID.randomUUID();

    private ReservationRequest request(String key, int quantity) {
        return new ReservationRequest(orderId, key, List.of(new ReservationLine(1, quantity)));
    }

    @Test
    void reserve_whenRepositoryCreates_thenReturnsCreated() {
        var request = request("k1", 2);
        var created = new ReserveOutcome.Created(Reservation.reserved(request));
        when(repository.reserve(any())).thenReturn(created);

        assertThat(useCase.reserve(request)).isEqualTo(created);
    }

    @Test
    void reserve_whenSameKeyAndSameBody_thenReplayed() {
        var request = request("k1", 2);
        var replayed = new ReserveOutcome.Replayed(Reservation.reserved(request));
        when(repository.reserve(any())).thenReturn(replayed);

        assertThat(useCase.reserve(request)).isInstanceOf(ReserveOutcome.Replayed.class);
    }

    @Test
    void reserve_whenSameKeyWithDifferentBody_thenKeyReused() {
        var stored = new ReserveOutcome.Replayed(Reservation.reserved(request("k1", 2)));
        when(repository.reserve(any())).thenReturn(stored);

        assertThatThrownBy(() -> useCase.reserve(request("k1", 5))).isInstanceOf(IdempotencyKeyReusedException.class);
    }

    @Test
    void reserve_whenSameOrderWithAnotherKey_thenReplayedEvenIfBodyDiffers() {
        var stored = new ReserveOutcome.Replayed(Reservation.reserved(request("k1", 2)));
        when(repository.reserve(any())).thenReturn(stored);

        assertThat(useCase.reserve(request("k2", 5))).isEqualTo(stored);
    }

    @Test
    void reserve_whenOutOfStock_thenPropagates() {
        when(repository.reserve(any())).thenThrow(new OutOfStockException(1));

        assertThatThrownBy(() -> useCase.reserve(request("k1", 2))).isInstanceOf(OutOfStockException.class);
    }

    @Test
    void releaseAndCommit_whenCalled_thenDelegateByOrder() {
        useCase.release(orderId);
        useCase.commit(orderId);

        verify(repository).release(orderId);
        verify(repository).commit(orderId);
    }

    @Test
    void get_whenProductExists_thenLevel() {
        when(repository.findStock(1)).thenReturn(Optional.of(new StockLevel(1, 40)));

        assertThat(useCase.get(1).available()).isEqualTo(40);
    }

    @Test
    void get_whenProductUnknown_thenNotFound() {
        when(repository.findStock(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.get(99)).isInstanceOf(StockItemNotFoundException.class);
    }
}
